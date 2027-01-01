package com.kh.wineparty.token.util;

import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class TokenUtilTest {
    private TokenUtil util;
    private CustomUserDetails user;

    @BeforeEach
    void setup() {
        util = new TokenUtil();
        // 테스트 전용 키 (실제 비밀키와 무관)
        ReflectionTestUtils.setField(util, "secret", Base64.getEncoder().encodeToString(new byte[32]));
        ReflectionTestUtils.setField(util, "minutes", 15L);
        util.init();
        user = CustomUserDetails.builder().username("testuser").build();
    }

    @Test
    void accessTokenCanBeVerified() {
        assertEquals("testuser", util.parseJwt(util.getAccessToken(user)).getSubject());
    }

    @Test
    void refreshTokenCannotBeUsedForAuthentication() {
        assertThrows(JwtException.class, () -> util.parseJwt(util.getRefreshToken(user)));
    }
}
