package com.kh.wineparty.comment.model.dto;
import com.kh.wineparty.comment.model.vo.Comment;
import lombok.*;
import java.time.LocalDateTime;
import java.util.Objects;
@Getter @Builder
public class CommentResponseDto {
    private Long commentNo;
    private String memberName;
    private String attendStatus;
    private String commentContent;
    private LocalDateTime createdAt;
    private boolean mine;
    public static CommentResponseDto from(Comment c, Long loginMemberNo) {
        return CommentResponseDto.builder().commentNo(c.getCommentNo()).memberName(c.getMemberName())
                .attendStatus(c.getAttendStatus()).commentContent(c.getCommentContent())
                .createdAt(c.getCreatedAt()).mine(loginMemberNo != null && Objects.equals(loginMemberNo,c.getMemberNo())).build();
    }
}
