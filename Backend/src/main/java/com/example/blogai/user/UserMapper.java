package com.example.blogai.user;

import com.example.blogai.auth.dto.RegisterRequest;
import com.example.blogai.user.dto.ChangePasswordRequest;
import com.example.blogai.user.dto.UpdateProfileRequest;
import com.example.blogai.user.dto.PublicUserResponse;
import com.example.blogai.user.dto.UserResponse;
import com.example.blogai.user.entity.User;

import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface UserMapper {

    User toUser(RegisterRequest request);
    @Mapping(target = "isFollowing", expression = "java(isFollowing)")
    UserResponse toResponse(User user, @Context boolean isFollowing);

    // ✅ giữ lại overload không cần isFollowing (cho các chỗ không cần check follow)
//    @Mapping(target = "isFollowing", constant = "false")
    UserResponse toResponse(User user);

    /** Public view of another user: no email or role (audit 28/11 S-1). */
    @Mapping(target = "isFollowing", expression = "java(isFollowing)")
    PublicUserResponse toPublicResponse(User user, @Context boolean isFollowing);

    @Mapping(target = "isFollowing", constant = "false")
    PublicUserResponse toPublicResponse(User user);


    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "avatarUrl", ignore = true)  // S3 xử lý riêng
    void updateProfileUser(@MappingTarget User user, UpdateProfileRequest request);

    @Mapping(source = "newPassword", target = "passwordHash")
    void updatePasswordUser(@MappingTarget User user, ChangePasswordRequest request);

}
