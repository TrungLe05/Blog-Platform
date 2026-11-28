package com.example.blogai.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Uploaded media on S3. Key layout (one prefix per owner, so deleting a blog or user removes its files):
 * <ul>
 *   <li>{@code avatars/{userId}/{uuid}.{ext}}</li>
 *   <li>{@code blogs/{blogId}/cover/{uuid}.{ext}} and {@code blogs/{blogId}/images/{uuid}.{ext}}</li>
 *   <li>{@code chat_files/{conversationId}/{uuid}/{original file name}}</li>
 * </ul>
 * Objects are served from {@link #publicPrefix()}: the bucket needs a policy allowing public
 * {@code s3:GetObject} (or a CloudFront distribution set as {@code storage.s3.public-url}).
 */
@Service
@Slf4j
public class S3StorageService {

    private static final Map<String, String> IMAGE_EXTENSIONS = Map.of(
            "image/jpeg", "jpg", "image/jpg", "jpg", "image/png", "png",
            "image/gif", "gif", "image/webp", "webp", "image/avif", "avif");

    /** Keys never change content, so browsers and CDNs may cache them for good. */
    private static final String CACHE_FOREVER = "public, max-age=31536000, immutable";

    private final S3Client s3;
    private final String bucket;
    private final String publicUrl;

    public S3StorageService(S3Client s3,
                            @Value("${storage.s3.bucket}") String bucket,
                            @Value("${storage.s3.region}") String region,
                            @Value("${storage.s3.public-url:}") String publicUrl,
                            @Value("${storage.s3.endpoint:}") String endpoint) {
        this.s3 = s3;
        this.bucket = bucket;
        String base;
        if (!publicUrl.isBlank()) base = publicUrl;
        else if (!endpoint.isBlank()) base = endpoint + "/" + bucket;
        else base = "https://" + bucket + ".s3." + region + ".amazonaws.com";
        this.publicUrl = base.replaceAll("/+$", "");
    }

    // ===== UPLOAD =====

    /** Avatar: {@code avatars/{userId}/…} */
    public String upload(MultipartFile file, String ownerId, UploadType type) throws IOException {
        String key = type.getFolder() + "/" + ownerId + "/" + UUID.randomUUID() + "." + imageExtension(file);
        return put(key, file.getBytes(), file.getContentType(), null);
    }

    /** Blog cover: {@code blogs/{blogId}/cover/…} */
    public String uploadCoverImage(MultipartFile file, String blogId) throws IOException {
        String key = "blogs/" + blogId + "/cover/" + UUID.randomUUID() + "." + imageExtension(file);
        return put(key, file.getBytes(), file.getContentType(), null);
    }

    /** Image pasted into a blog's content (see HtmlImageProcessor): {@code blogs/{blogId}/images/…} */
    public String uploadBytes(byte[] bytes, String contentType, String blogId) {
        String ext = IMAGE_EXTENSIONS.getOrDefault(lower(contentType), "bin");
        return put("blogs/" + blogId + "/images/" + UUID.randomUUID() + "." + ext, bytes, contentType, null);
    }

    /** Chat attachment; non-images are served as downloads under their original name. */
    public FileUploadResponse uploadChatFile(MultipartFile file, String conversationId) throws IOException {
        String originalName = file.getOriginalFilename();
        String mimeType = file.getContentType();
        boolean isImage = mimeType != null && mimeType.startsWith("image/");
        String key = "chat_files/" + conversationId + "/" + UUID.randomUUID() + "/" + safeFileName(originalName);
        String disposition = isImage ? null
                : "attachment; filename*=UTF-8''" + URLEncoder.encode(originalName == null ? "file" : originalName,
                        StandardCharsets.UTF_8).replace("+", "%20");

        String url = put(key, file.getBytes(), mimeType, disposition);
        return FileUploadResponse.builder()
                .url(url)
                .fileName(originalName)
                .fileSize(file.getSize())
                .mimeType(mimeType)
                .isImage(isImage)
                .build();
    }

    /** Stores bytes under {@code key} and returns the public URL. */
    private String put(String key, byte[] bytes, String contentType, String contentDisposition) {
        var request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType == null || contentType.isBlank() ? "application/octet-stream" : contentType)
                .cacheControl(CACHE_FOREVER);
        if (contentDisposition != null) request.contentDisposition(contentDisposition);
        try {
            s3.putObject(request.build(), RequestBody.fromBytes(bytes));
        } catch (Exception e) {
            log.error("S3 upload failed for {}: {}", key, e.getMessage());
            throw new RuntimeException("Failed to upload file to S3", e);
        }
        return urlOf(key);
    }

    // ===== URLS =====

    /** Every stored file's URL starts with this, followed by "/" and the key. */
    public String publicPrefix() {
        return publicUrl + "/";
    }

    /** True for files this app stored (anything else, e.g. a Google avatar, is never deleted). */
    public boolean isOwnUrl(String url) {
        return url != null && url.startsWith(publicPrefix());
    }

    private String urlOf(String key) {
        return publicPrefix() + key;
    }

    // ===== DELETE =====

    /** Deletes one stored file by URL; URLs of other hosts are ignored. */
    public void delete(String fileUrl) {
        if (!isOwnUrl(fileUrl)) return;
        String key = fileUrl.substring(publicPrefix().length());
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(key));
        } catch (Exception e) {
            log.warn("Failed to delete {}: {}", key, e.getMessage());
        }
    }

    /** Deletes a blog's cover and content images ({@code blogs/{blogId}/}). */
    public void deleteBlogFolder(String blogId) {
        deletePrefix("blogs/" + blogId + "/");
    }

    /**
     * Deletes the content images of a blog ({@code blogs/{blogId}/images/}) that {@code html}
     * no longer references, e.g. an image the writer removed or one uploaded by an earlier save
     * (audit 28/11 M-3). The cover lives in {@code cover/} and is not touched.
     */
    public void deleteUnreferencedBlogImages(String blogId, String html) {
        String prefix = "blogs/" + blogId + "/images/";
        String content = html == null ? "" : html;
        try {
            List<ObjectIdentifier> ids = new ArrayList<>();
            for (S3Object object : s3.listObjectsV2Paginator(b -> b.bucket(bucket).prefix(prefix)).contents()) {
                if (content.contains(urlOf(object.key()))) continue;
                ids.add(ObjectIdentifier.builder().key(object.key()).build());
                if (ids.size() == 1000) flushDelete(ids);
            }
            if (!ids.isEmpty()) flushDelete(ids);
        } catch (Exception e) {
            log.warn("Failed to clean unreferenced images under {}: {}", prefix, e.getMessage());
        }
    }

    /** Deletes a user's avatars ({@code avatars/{userId}/}). */
    public void deleteUserFolder(String userId) {
        deletePrefix("avatars/" + userId + "/");
    }

    private void deletePrefix(String prefix) {
        try {
            List<ObjectIdentifier> ids = new ArrayList<>();
            for (S3Object object : s3.listObjectsV2Paginator(b -> b.bucket(bucket).prefix(prefix)).contents()) {
                ids.add(ObjectIdentifier.builder().key(object.key()).build());
                if (ids.size() == 1000) flushDelete(ids); // DeleteObjects takes at most 1000 keys
            }
            if (!ids.isEmpty()) flushDelete(ids);
        } catch (Exception e) {
            log.warn("Failed to delete prefix {}: {}", prefix, e.getMessage());
        }
    }

    private void flushDelete(List<ObjectIdentifier> ids) {
        var batch = List.copyOf(ids);
        s3.deleteObjects(b -> b.bucket(bucket).delete(Delete.builder().objects(batch).quiet(true).build()));
        ids.clear();
    }

    // ===== HELPERS =====

    private static String imageExtension(MultipartFile file) {
        String ext = IMAGE_EXTENSIONS.get(lower(file.getContentType()));
        if (ext != null) return ext;
        String name = file.getOriginalFilename();
        if (name != null && name.contains(".")) {
            String fromName = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            if (fromName.matches("[a-z0-9]{1,5}")) return fromName;
        }
        return "bin";
    }

    /** Keeps the name readable in the URL but limited to URL-safe characters. */
    static String safeFileName(String name) {
        if (name == null || name.isBlank()) return "file";
        String safe = name.replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^[._]+", "");
        if (safe.isEmpty()) return "file";
        return safe.length() > 120 ? safe.substring(safe.length() - 120) : safe;
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
