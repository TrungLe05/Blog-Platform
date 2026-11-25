package com.example.blogai.Controller;

import com.example.blogai.Exception.AppException;
import com.example.blogai.Service.CloudinaryStorageService;
import com.example.blogai.Service.MessageService;
import com.example.blogai.dtos.response.ApiResponse;
import com.example.blogai.dtos.response.FileUploadResponse;
import com.example.blogai.dtos.response.MessageResponse;
import com.example.blogai.dtos.request.SendMessageRequest;
import com.example.blogai.entities.User;
import com.example.blogai.enums.ErrorCode;
import com.google.common.net.HttpHeaders;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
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
import java.util.List;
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
        // Chỉ cho phép download từ Cloudinary của mình
        if (!url.startsWith("https://res.cloudinary.com/dr9fmlahy/")) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        RestTemplate restTemplate = new RestTemplate();
        byte[] bytes = restTemplate.getForObject(url, byte[].class);
        if (bytes == null) throw new AppException(ErrorCode.FILE_UPLOAD_FAILED);

        String encodedFileName;
        try {
            encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
                    .replace("+", "%20");
        } catch (Exception e) {
            encodedFileName = "file";
        }

        byte[] finalBytes = bytes;
        StreamingResponseBody body = outputStream -> {
            outputStream.write(finalBytes);
            outputStream.flush();
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encodedFileName)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(bytes.length))
                .body(body);
    }
}
