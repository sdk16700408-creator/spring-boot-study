package com.kh.wineparty.member.model.dao;
import com.kh.wineparty.member.model.vo.Member;
import org.apache.ibatis.annotations.*;
@Mapper
public interface MemberMapper {
    @Select("SELECT COUNT(*) FROM TB_MEMBER WHERE MEMBER_ID = #{memberId}")
    int countByMemberId(@Param("memberId") String memberId);
    @Insert("""
        INSERT INTO TB_MEMBER(MEMBER_NO,MEMBER_ID,MEMBER_PWD,MEMBER_NAME)
        VALUES(SEQ_WINE_MEMBER.NEXTVAL,#{memberId},#{memberPwd},#{memberName})
        """)
    int insertMember(Member member);
}
