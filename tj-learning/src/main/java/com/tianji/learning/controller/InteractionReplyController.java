package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.service.IInteractionReplyService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * <p>
 * 互动问题的回答或评论 前端控制器
 * </p>
 *
 * @author Zhihong
 * @since 2025-12-03
 */
@RestController
@RequestMapping("/replies")
@RequiredArgsConstructor
@Api(tags = "问答详情页的相关接口")
public class InteractionReplyController {

    private final IInteractionReplyService replyService;

    @PostMapping
    @ApiOperation("新增回答或评论")
    public void saveReply(@Valid @RequestBody ReplyDTO dto){
        replyService.saveReply(dto);
    }

    @GetMapping("page")
    @ApiOperation("分页查询问答详情页的回答列表")
    public PageDTO<ReplyVO> queryReplyVoPage(ReplyPageQuery query){
        return replyService.queryReplyVoPage(query);
    }
}
