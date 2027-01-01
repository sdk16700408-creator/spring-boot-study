package com.kh.wineparty.member.model.dto;
import jakarta.validation.constraints.*;
import lombok.Data;
@Data
public class MemberDto {
    @NotBlank(message="아이디를 입력해 주세요.")
    @Pattern(regexp="[A-Za-z0-9_]{4,30}", message="아이디는 영문, 숫자, 밑줄 4~30자입니다.")
    private String memberId;
    @NotBlank(message="비밀번호를 입력해 주세요.")
    @Size(min=4,max=50,message="비밀번호는 4~50자입니다.")
    private String memberPwd;
    @NotBlank(message="이름을 입력해 주세요.")
    @Size(max=20,message="이름은 최대 20자입니다.")
    private String memberName;
}
