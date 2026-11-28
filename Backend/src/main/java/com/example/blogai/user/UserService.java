package com.example.blogai.user;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.common.response.PagedResponse;
import com.example.blogai.follow.FollowRepository;
import com.example.blogai.storage.S3StorageService;
import com.example.blogai.storage.UploadType;
import com.example.blogai.user.dto.ChangePasswordRequest;
import com.example.blogai.user.dto.UpdateProfileRequest;
import com.example.blogai.user.dto.PublicUserResponse;
import com.example.blogai.user.dto.UserResponse;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class UserService {

    UserMapper userMapper;

    UserRepository userRepository;

    PasswordEncoder passwordEncoder;

    S3StorageService storageService;

    FollowRepository followRepository;
    public PublicUserResponse getUser(UUID userId, UUID currentUserId) {
        var user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        // "following" = the current user follows this profile (was reversed)
        return userMapper.toPublicResponse(user, followRepository.existsByFollowerIdAndFollowingId(currentUserId, userId));
    }

    public UserResponse getMe(String email){
        var user = userRepository.findByEmail(email).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        return userMapper.toResponse(user);
    }

    public UserResponse updateMe(String email, UpdateProfileRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        if (request.getFullName() != null) request.setFullName(request.getFullName().trim());
        userMapper.updateProfileUser(user, request);

        // Upload avatar nếu có
        try {
            if (request.getAvatarUrl() != null && !request.getAvatarUrl().isEmpty()) {
                // Upload trước, chỉ xoá avatar cũ khi đã có ảnh mới — nếu upload lỗi user vẫn giữ ảnh cũ.
                // Avatar từ Google/GitHub không nằm trong bucket nên không xoá.
                String oldAvatar = user.getAvatarUrl();
                String avatarUrl = storageService.upload(
                        request.getAvatarUrl(), user.getId().toString(), UploadType.AVATAR);
                user.setAvatarUrl(avatarUrl);
                user.setAvatarCustomized(true);
                storageService.delete(oldAvatar); // only files in our bucket are deleted
            }
        } catch (IOException e) {
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }

        return userMapper.toResponse(userRepository.save(user));
    }

    public UserResponse updatePassword(String email, ChangePasswordRequest request) {
        var user = userRepository.findByEmail(email).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        if(!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash()))
            throw new AppException(ErrorCode.CURRENT_PASSWORD_INCORRECT);

        if(!request.getNewPassword().equals(request.getConfirmPassword()))
            throw new AppException(ErrorCode.PASSWORD_CONFIRMATION_MISMATCH);

        userMapper.updatePasswordUser(user, request);
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        return userMapper.toResponse(userRepository.save(user));
    }

    public User findById(UUID id){
        return userRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
    }

    public List<UserResponse> getAllUser(){
        return userRepository.findAll().stream().map(userMapper::toResponse).toList();
    }

    /**
     * Tìm kiếm user theo keyword (fullName), có phân trang.
     *
     * @param keyword   từ khoá tìm kiếm (trống → trả trang đầu không filter)
     * @param page      trang hiện tại, 0-based
     * @param size      số item/trang (mặc định 10)
     * @param currentUserId loại trừ chính user đang gọi khỏi kết quả
     */
    public PagedResponse<PublicUserResponse> searchUsers(
            String keyword,
            int page,
            int size,
            UUID currentUserId
    ) {
        // Nếu keyword trắng → trả empty thay vì dump toàn bộ DB
        if (!StringUtils.hasText(keyword)) {
            return PagedResponse.<PublicUserResponse>builder()
                    .items(List.of())
                    .page(page).size(size)
                    .totalElements(0).totalPages(0)
                    .hasNext(false).hasPrevious(false)
                    .build();
        }

        Pageable pageable = PageRequest.of(page, size);
        var resultPage = userRepository.searchByKeyword(
                keyword.trim(), currentUserId, pageable
        );

        var items = resultPage.getContent().stream()
                .map(u -> userMapper.toPublicResponse(
                        u,
                        followRepository.existsByFollowerIdAndFollowingId(currentUserId, u.getId())
                ))
                .toList();

        return PagedResponse.of(resultPage.map(u -> items.get(resultPage.getContent().indexOf(u))));
    }

}
