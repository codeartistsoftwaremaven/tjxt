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
@RequestMapping("/admin/replies")
@RequiredArgsConstructor
@Api(tags = "管理端问答详情页的相关接口")
public class InteractionReplyAdminController {

    private final IInteractionReplyService replyService;

    @GetMapping("page")
    @ApiOperation("分页查询问答详情页的回答列表")
    public PageDTO<ReplyVO> queryReplyVoPageAdmin(ReplyPageQuery query){
        return replyService.queryReplyVoPageAdmin(query);
    }

    @PutMapping("/{id}/hidden/{hidden}")
    @ApiOperation("显示或隐藏评论")
    public void hiddenReplyAdmin(@PathVariable("id") Long id,@PathVariable("hidden") Boolean hidden){
        replyService.hiddenReplyAdmin(id,hidden);
    }

    @GetMapping("/{id}")
    @ApiOperation("查询指定id的评论-管理端")
    public ReplyVO quertyReplyVO(@PathVariable("id") Long id){
        return replyService.queryAdminReplyById(id);
    }
}
