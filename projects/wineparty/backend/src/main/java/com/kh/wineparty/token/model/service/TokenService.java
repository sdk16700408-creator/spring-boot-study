package com.kh.wineparty.token.model.service;

import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import com.kh.wineparty.token.util.TokenUtil;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TokenService {
    private final TokenUtil tokenUtil;

    public Map<String, String> getTokens(CustomUserDetails user) {
        return Map.of("accessToken", tokenUtil.getAccessToken(user),
                      "refreshToken", tokenUtil.getRefreshToken(user));
    }
}
