package com.kh.wineparty.member.controller;
import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import com.kh.wineparty.auth.model.dto.MemberResponseDto;
import com.kh.wineparty.member.model.dto.MemberDto;
import com.kh.wineparty.member.model.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/members") @RequiredArgsConstructor
public class MemberController {
    private final MemberService memberService;
    @PostMapping
    public ResponseEntity<Void> insertMember(@Valid @RequestBody MemberDto dto) {
        memberService.insert(dto);
        return ResponseEntity.status(201).build();
    }
    // 수업의 인증 상태 복원용 API. 회원 수정/탈퇴는 구현하지 않는다.
    @GetMapping("/me")
    public ResponseEntity<MemberResponseDto> me(@AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(MemberResponseDto.from(user));
    }
}
