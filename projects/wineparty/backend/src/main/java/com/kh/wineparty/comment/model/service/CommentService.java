package com.kh.wineparty.comment.model.service;
import com.kh.wineparty.exception.ApiException;
import com.kh.wineparty.comment.model.vo.Comment;
import com.kh.wineparty.comment.model.dto.*;
import com.kh.wineparty.comment.model.dao.CommentMapper;
import com.kh.wineparty.post.model.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Objects;
@Service @RequiredArgsConstructor
public class CommentService {
    private final CommentMapper commentMapper;
    private final PostService postService;

    @Transactional
    public void save(Long postNo, Long memberNo, CommentRequestDto dto) {
        postService.requirePost(postNo);
        if (commentMapper.countByPostAndMember(postNo,memberNo) > 0)
            throw new ApiException(HttpStatus.CONFLICT,"이미 참여 의사를 등록했습니다. 수정 기능을 이용해 주세요.");
        try {
            if (commentMapper.insertComment(Comment.of(postNo,memberNo,dto)) != 1)
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,"참여 의사 등록에 실패했습니다.");
        } catch (DuplicateKeyException e) {
            // 동시 요청으로 두 INSERT가 접근하는 경우 DB UNIQUE 제약조건도 검사한다.
            throw new ApiException(HttpStatus.CONFLICT,"이미 참여 의사를 등록했습니다.");
        }
    }

    @Transactional(readOnly=true)
    public CommentListResponseDto findByPostNo(Long postNo, Long loginMemberNo) {
        postService.requirePost(postNo);
        var comments = commentMapper.findByPostNo(postNo).stream()
                .map(c -> CommentResponseDto.from(c, loginMemberNo)).toList();
        int yes=0, no=0, undecided=0;
        for (AttendCountDto count : commentMapper.countByStatus(postNo)) {
            switch (count.getAttendStatus()) {
                case "Y" -> yes=count.getCnt();
                case "N" -> no=count.getCnt();
                case "U" -> undecided=count.getCnt();
            }
        }
        return CommentListResponseDto.builder().yesCount(yes).noCount(no)
                .undecidedCount(undecided).comments(comments).build();
    }

    @Transactional
    public void update(Long commentNo, Long memberNo, CommentRequestDto dto) {
        requireOwner(commentNo,memberNo);
        if (commentMapper.updateComment(commentNo,memberNo,dto) != 1)
            throw new ApiException(HttpStatus.NOT_FOUND,"참여 의사를 찾을 수 없습니다.");
    }

    @Transactional
    public void delete(Long commentNo, Long memberNo) {
        requireOwner(commentNo,memberNo);
        if (commentMapper.deleteComment(commentNo,memberNo) != 1)
            throw new ApiException(HttpStatus.NOT_FOUND,"참여 의사를 찾을 수 없습니다.");
    }

    // 수정/삭제에 공통인 검증만 추출한다. 화면에서 버튼을 숨겨도 서버 검증은 필요하다.
    private void requireOwner(Long commentNo,Long memberNo) {
        Comment comment = commentMapper.findByCommentNo(commentNo)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,"참여 의사를 찾을 수 없습니다."));
        if (!Objects.equals(comment.getMemberNo(),memberNo))
            throw new ApiException(HttpStatus.FORBIDDEN,"본인의 참여 의사만 수정하거나 삭제할 수 있습니다.");
    }
}
