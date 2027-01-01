package com.kh.wineparty.comment.model.vo;
import com.kh.wineparty.comment.model.dto.CommentRequestDto;
import lombok.*;
import java.time.LocalDateTime;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Comment {
    private Long commentNo;
    private Long postNo;
    private Long memberNo;
    private String memberName;
    private String attendStatus;
    private String commentContent;
    private LocalDateTime createdAt;
    public static Comment of(Long postNo, Long memberNo, CommentRequestDto dto) {
        return Comment.builder().postNo(postNo).memberNo(memberNo)
                .attendStatus(dto.getAttendStatus()).commentContent(dto.getCommentContent()).build();
    }
}
