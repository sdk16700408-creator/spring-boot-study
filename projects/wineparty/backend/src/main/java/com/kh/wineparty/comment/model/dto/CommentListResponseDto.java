package com.kh.wineparty.comment.model.dto;
import lombok.*;
import java.util.List;
@Getter @Builder
public class CommentListResponseDto {
    private int yesCount;
    private int noCount;
    private int undecidedCount;
    private List<CommentResponseDto> comments;
}
