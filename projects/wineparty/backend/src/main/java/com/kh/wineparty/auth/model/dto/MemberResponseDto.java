package com.kh.wineparty.auth.model.dto;
import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import lombok.*;
@Getter @Builder
public class MemberResponseDto {
    private String memberId;
    private String memberName;
    private String role;
    public static MemberResponseDto from(CustomUserDetails user) {
        return MemberResponseDto.builder().memberId(user.getUsername()).memberName(user.getMemberName())
                .role(user.getAuthorities().iterator().next().getAuthority()).build();
    }
}
