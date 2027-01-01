package com.kh.wineparty.comment.model.service;

import com.kh.wineparty.comment.model.vo.Comment;
import com.kh.wineparty.comment.model.dto.CommentRequestDto;
import com.kh.wineparty.comment.model.dao.CommentMapper;
import com.kh.wineparty.exception.ApiException;
import com.kh.wineparty.post.model.service.PostService;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommentServiceTest {
    private CommentMapper mapper;
    private PostService posts;
    private CommentService service;
    @BeforeEach void setup() {
        mapper=mock(CommentMapper.class);
        posts=mock(PostService.class);
        service=new CommentService(mapper,posts);
    }
    @Test void duplicateRegistrationIsRejected() {
        when(mapper.countByPostAndMember(101L,1L)).thenReturn(1);
        CommentRequestDto dto=new CommentRequestDto(); dto.setAttendStatus("Y");
        ApiException e=assertThrows(ApiException.class,()->service.save(101L,1L,dto));
        assertEquals(409,e.getStatus().value());
        verify(mapper,never()).insertComment(any());
    }
    @Test void otherMemberCannotDelete() {
        when(mapper.findByCommentNo(10L)).thenReturn(Optional.of(Comment.builder().memberNo(1L).build()));
        ApiException e=assertThrows(ApiException.class,()->service.delete(10L,2L));
        assertEquals(403,e.getStatus().value());
        verify(mapper,never()).deleteComment(anyLong(),anyLong());
    }
    @Test void otherMemberCannotUpdate() {
        when(mapper.findByCommentNo(10L)).thenReturn(Optional.of(Comment.builder().memberNo(1L).build()));
        CommentRequestDto dto=new CommentRequestDto();dto.setAttendStatus("N");
        ApiException e=assertThrows(ApiException.class,()->service.update(10L,2L,dto));
        assertEquals(403,e.getStatus().value());
        verify(mapper,never()).updateComment(anyLong(),anyLong(),any());
    }
    @Test void emptyCountsAreZero() {
        when(mapper.findByPostNo(101L)).thenReturn(List.of());
        when(mapper.countByStatus(101L)).thenReturn(List.of());
        var result=service.findByPostNo(101L,null);
        assertEquals(0,result.getYesCount());
        assertEquals(0,result.getNoCount());
        assertEquals(0,result.getUndecidedCount());
        assertTrue(result.getComments().isEmpty());
    }
    @Test void ownerCanDelete() {
        when(mapper.findByCommentNo(10L)).thenReturn(Optional.of(Comment.builder().memberNo(1L).build()));
        when(mapper.deleteComment(10L,1L)).thenReturn(1);
        service.delete(10L,1L);
        verify(mapper).deleteComment(10L,1L);
    }
}
