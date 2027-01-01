package com.kh.wineparty.post.model.dto;
import com.kh.wineparty.post.model.vo.Post;
import lombok.*;
import java.time.LocalDateTime;
@Getter @Builder
public class PostResponseDto {
    private Long postNo;
    private String postTitle;
    private String postContent;
    private LocalDateTime createdAt;
    private LocalDateTime meetingDate;
    private String meetingLocation;
    public static PostResponseDto from(Post p) {
        return PostResponseDto.builder().postNo(p.getPostNo()).postTitle(p.getPostTitle())
                .postContent(p.getPostContent()).createdAt(p.getCreatedAt())
                .meetingDate(p.getMeetingDate()).meetingLocation(p.getMeetingLocation()).build();
    }
}
