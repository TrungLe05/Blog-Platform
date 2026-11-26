package com.example.blogai.chat;

import com.example.blogai.chat.dto.MessageResponse;
import com.example.blogai.chat.dto.SendMessageRequest;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.storage.CloudinaryStorageService;
import com.example.blogai.storage.FileUploadResponse;
import com.example.blogai.user.entity.User;

import com.google.common.net.HttpHeaders;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/messages")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class MessageController {

    MessageService messageService;
     CloudinaryStorageService cloudinaryStorageService;

    @GetMapping("{conversationId}")
    public ApiResponse<List<MessageResponse>> getMessages(
            @AuthenticationPrincipal User user,
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String before){
        return ApiResponse.<List<MessageResponse>>builder()
                .result(messageService.getMessages(
                        conversationId,
                        user.getId(), limit, before)
                )
                .build();
    }

    @PostMapping("/{conversationId}")
    public ApiResponse<MessageResponse> send(
            @AuthenticationPrincipal User user,
            @PathVariable UUID conversationId,
            @RequestBody SendMessageRequest request
    ){
        return ApiResponse.<MessageResponse>builder()
                .result(messageService.sendMessage(
                        user.getId(),
                        conversationId,
                        request
                        ))
                .build();
    }

    @PatchMapping("/{conversationId}/read")
    public ApiResponse<Void> markAsRead(
            @AuthenticationPrincipal User user,
            @PathVariable UUID conversationId) {
        messageService.markAsRead(conversationId, user.getId());
        return ApiResponse.<Void>builder().message("Marked as read").build();
    }

    @PostMapping("/upload/chat")
    public ApiResponse<FileUploadResponse> uploadChatFile(
            @AuthenticationPrincipal User user,
            @RequestParam("file") MultipartFile file,
            @RequestParam("conversationId") String conversationId
    ) throws IOException {
        // Giới hạn 10MB
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new AppException(ErrorCode.FILE_TOO_LARGE);
        }
        // Only participants may upload into a conversation, and only the file types the UI offers (audit M-6)
        messageService.requireParticipant(UUID.fromString(conversationId), user.getId());
        if (!isAllowedChatFile(file)) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        return ApiResponse.<FileUploadResponse>builder()
                .result(cloudinaryStorageService.uploadChatFile(file, conversationId))
                .build();
    }

    @GetMapping("/download")
    public ResponseEntity<StreamingResponseBody> downloadFile(
            @RequestParam String url,
            @RequestParam String fileName,
            @AuthenticationPrincipal User user
    ) {
        // Only proxy files from our own Cloudinary cloud (configured, not hard-coded)
        if (!url.startsWith(messageService.cloudinaryPrefix())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");

        // Stream straight through instead of buffering the whole file in memory
        StreamingResponseBody body = outputStream -> DOWNLOAD_CLIENT.execute(
                URI.create(url), HttpMethod.GET, null,
                upstream -> upstream.getBody().transferTo(outputStream));

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encodedFileName)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .body(body);
    }

    private static final RestTemplate DOWNLOAD_CLIENT = new RestTemplate();

    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("jpg", "jpeg", "png", "gif", "webp", "pdf", "doc", "docx", "txt", "xlsx", "pptx");

    private static boolean isAllowedChatFile(MultipartFile file) {
        String name = file.getOriginalFilename();
        String contentType = file.getContentType();
        if (name == null || contentType == null || !name.contains(".")) return false;
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase();
        // svg can carry script, so images are limited to raster formats
        return ALLOWED_EXTENSIONS.contains(ext) && !contentType.contains("svg");
    }
}
