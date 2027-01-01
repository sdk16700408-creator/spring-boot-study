package com.kh.wineparty.auth.model.service;
import com.kh.wineparty.auth.model.dao.AuthMapper;
import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import com.kh.wineparty.member.model.vo.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import java.util.List;
@Service @RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {
    private final AuthMapper authMapper;
    @Override
    public UserDetails loadUserByUsername(String username) {
        Member member = authMapper.loadUser(username)
                .orElseThrow(() -> new UsernameNotFoundException("회원 정보를 찾을 수 없습니다."));
        return CustomUserDetails.builder()
                .memberNo(member.getMemberNo()).username(member.getMemberId())
                .password(member.getMemberPwd()).memberName(member.getMemberName())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"))).build();
    }
}
