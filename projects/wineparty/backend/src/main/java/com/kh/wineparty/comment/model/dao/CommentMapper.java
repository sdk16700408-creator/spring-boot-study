package com.kh.wineparty.comment.model.dao;
import com.kh.wineparty.comment.model.vo.Comment;
import com.kh.wineparty.comment.model.dto.AttendCountDto;
import com.kh.wineparty.comment.model.dto.CommentRequestDto;
import org.apache.ibatis.annotations.*;
import java.util.*;
@Mapper
public interface CommentMapper {
    @Select("SELECT COUNT(*) FROM TB_COMMENT WHERE POST_NO=#{postNo} AND MEMBER_NO=#{memberNo}")
    int countByPostAndMember(@Param("postNo") Long postNo,@Param("memberNo") Long memberNo);
    @Insert("""
        INSERT INTO TB_COMMENT(COMMENT_NO,POST_NO,MEMBER_NO,ATTEND_STATUS,COMMENT_CONTENT)
        VALUES(SEQ_WINE_COMMENT.NEXTVAL,#{postNo},#{memberNo},#{attendStatus},#{commentContent,jdbcType=VARCHAR})
        """)
    int insertComment(Comment comment);
    @Select("""
        SELECT C.COMMENT_NO,C.POST_NO,C.MEMBER_NO,M.MEMBER_NAME,C.ATTEND_STATUS,C.COMMENT_CONTENT,C.CREATED_AT
        FROM TB_COMMENT C JOIN TB_MEMBER M ON C.MEMBER_NO=M.MEMBER_NO
        WHERE C.POST_NO=#{postNo} ORDER BY C.CREATED_AT DESC,C.COMMENT_NO DESC
        """)
    List<Comment> findByPostNo(@Param("postNo") Long postNo);
    @Select("""
        SELECT ATTEND_STATUS,COUNT(*) AS CNT FROM TB_COMMENT
        WHERE POST_NO=#{postNo} GROUP BY ATTEND_STATUS
        """)
    List<AttendCountDto> countByStatus(@Param("postNo") Long postNo);
    @Select("SELECT COMMENT_NO,POST_NO,MEMBER_NO,ATTEND_STATUS,COMMENT_CONTENT,CREATED_AT FROM TB_COMMENT WHERE COMMENT_NO=#{commentNo}")
    Optional<Comment> findByCommentNo(@Param("commentNo") Long commentNo);
    @Update("""
        UPDATE TB_COMMENT SET ATTEND_STATUS=#{dto.attendStatus},COMMENT_CONTENT=#{dto.commentContent,jdbcType=VARCHAR}
        WHERE COMMENT_NO=#{commentNo} AND MEMBER_NO=#{memberNo}
        """)
    int updateComment(@Param("commentNo") Long commentNo,@Param("memberNo") Long memberNo,@Param("dto") CommentRequestDto dto);
    @Delete("DELETE FROM TB_COMMENT WHERE COMMENT_NO=#{commentNo} AND MEMBER_NO=#{memberNo}")
    int deleteComment(@Param("commentNo") Long commentNo,@Param("memberNo") Long memberNo);
}
