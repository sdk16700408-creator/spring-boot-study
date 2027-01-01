package com.kh.wineparty.auth.model.service;
import com.kh.wineparty.auth.model.dto.*;
import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import com.kh.wineparty.token.model.service.TokenService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
@Service @RequiredArgsConstructor
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    public LoginResponseDto login(LoginRequestDto dto) {
        if (dto.getMemberPwd().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new BadCredentialsException("아이디 또는 비밀번호가 일치하지 않습니다.");
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.getMemberId(), dto.getMemberPwd()));
        CustomUserDetails user = (CustomUserDetails) auth.getPrincipal();
        Map<String, String> tokens = tokenService.getTokens(user);
        return LoginResponseDto.builder().memberId(user.getUsername())
                .memberName(user.getMemberName())
                .role(user.getAuthorities().iterator().next().getAuthority())
                .accessToken(tokens.get("accessToken"))
                .refreshToken(tokens.get("refreshToken")).build();
    }
}
