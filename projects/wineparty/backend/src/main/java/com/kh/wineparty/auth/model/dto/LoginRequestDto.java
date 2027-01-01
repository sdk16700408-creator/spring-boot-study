package com.kh.wineparty.auth.model.dto;
import jakarta.validation.constraints.*;
import lombok.Data;
@Data
public class LoginRequestDto {
    @NotBlank(message="아이디를 입력해 주세요.") @Size(max=30)
    private String memberId;
    @NotBlank(message="비밀번호를 입력해 주세요.") @Size(max=50)
    private String memberPwd;
}
