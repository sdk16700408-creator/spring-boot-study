package com.kh.wineparty.comment.model.dto;
import jakarta.validation.constraints.*;
import lombok.Data;
@Data
public class CommentRequestDto {
    @NotBlank(message="참여 여부를 선택해 주세요.")
    @Pattern(regexp="[YNU]",message="참석(Y), 불참(N), 미정(U)만 선택할 수 있습니다.")
    private String attendStatus;
    @Size(max=200,message="한마디는 최대 200자입니다.")
    private String commentContent;
}
