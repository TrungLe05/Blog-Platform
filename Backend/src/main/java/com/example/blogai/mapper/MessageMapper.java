package com.example.blogai.mapper;

import com.example.blogai.dtos.request.SendMessageRequest;
import com.example.blogai.dtos.response.MessageResponse;
import com.example.blogai.entities.Message;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MessageMapper {

    @Mapping(target = "type", ignore = true)
    @Mapping(target = "content", ignore = true)
    Message toEntity(SendMessageRequest request);

    @Mapping(target = "id",             source = "message.id")
    @Mapping(target = "conversationId", source = "message.conversation.id")
    @Mapping(target = "senderId",       source = "message.sender.id")
    @Mapping(target = "senderName",     source = "message.sender.fullName")
    @Mapping(target = "senderAvatar",   source = "message.sender.avatarUrl")
    @Mapping(target = "content",        source = "message.content")
    @Mapping(target = "type",           expression = "java(message.getType().name())")
    @Mapping(target = "fileUrl",        source = "message.fileUrl")
    @Mapping(target = "fileName",       source = "message.fileName")
    @Mapping(target = "fileSize",       source = "message.fileSize")
    @Mapping(target = "isRead",         source = "message.read")
    @Mapping(target = "createdAt",      source = "message.createdAt")
    MessageResponse toResponse(Message message);
}
