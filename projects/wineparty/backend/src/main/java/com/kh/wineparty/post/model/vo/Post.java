package com.kh.wineparty.post.model.vo;
import lombok.*;
import java.time.LocalDateTime;
@Getter @Setter @NoArgsConstructor
public class Post {
    private Long postNo;
    private String postTitle;
    private String postContent;
    private LocalDateTime createdAt;
    private LocalDateTime meetingDate;
    private String meetingLocation;
}
