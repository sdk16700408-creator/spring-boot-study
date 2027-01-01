package com.kh.wineparty.member.model.service;
import com.kh.wineparty.exception.ApiException;
import com.kh.wineparty.member.model.vo.Member;
import com.kh.wineparty.member.model.dto.MemberDto;
import com.kh.wineparty.member.model.dao.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
@Service @RequiredArgsConstructor
public class MemberService {
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    @Transactional
    public void insert(MemberDto dto) {
        if (dto.getMemberPwd().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ApiException(HttpStatus.BAD_REQUEST, "비밀번호는 UTF-8 기준 72바이트 이하로 입력해 주세요.");
        if (memberMapper.countByMemberId(dto.getMemberId()) > 0)
            throw new ApiException(HttpStatus.CONFLICT, "이미 존재하는 아이디입니다.");
        Member member = Member.create(dto.getMemberId(), passwordEncoder.encode(dto.getMemberPwd()), dto.getMemberName().trim());
        try {
            if (memberMapper.insertMember(member) != 1)
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "회원가입에 실패했습니다.");
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "이미 존재하는 아이디입니다.");
        }
    }
}
