package com.kh.wineparty.auth.model.dao;
import com.kh.wineparty.member.model.vo.Member;
import org.apache.ibatis.annotations.*;
import java.util.Optional;
@Mapper
public interface AuthMapper {
    @Select("SELECT MEMBER_NO,MEMBER_ID,MEMBER_PWD,MEMBER_NAME FROM TB_MEMBER WHERE MEMBER_ID = #{username}")
    Optional<Member> loadUser(@Param("username") String username);
}
