package com.kh.wineparty.auth.model.dto;
import lombok.*;
@Getter @Builder
public class LoginResponseDto {
    private String memberId;
    private String memberName;
    private String role;
    private String accessToken;
    private String refreshToken;
}
