package com.kh.wineparty.auth.model.vo;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
@Getter @Builder
public class CustomUserDetails implements UserDetails {
    private final Long memberNo;
    private final String username;
    private final String password;
    private final String memberName;
    private final Collection<? extends GrantedAuthority> authorities;
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
