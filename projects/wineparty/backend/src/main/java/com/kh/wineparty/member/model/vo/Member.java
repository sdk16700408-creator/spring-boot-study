package com.kh.wineparty.member.model.vo;
import lombok.*;
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Member {
    private Long memberNo;
    private String memberId;
    private String memberPwd;
    private String memberName;
    public static Member create(String id, String encodedPwd, String name) {
        return Member.builder().memberId(id).memberPwd(encodedPwd).memberName(name).build();
    }
}
