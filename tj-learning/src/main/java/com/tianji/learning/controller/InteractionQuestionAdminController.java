package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.service.IInteractionQuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * <p>
 * 互动提问的问题表 前端控制器
 * </p>
 *
 * @author Zhihong
 * @since 2025-12-03
 */
@RestController
@RequestMapping("/admin/questions")
@Api(tags="互动问答的相关接口")
@RequiredArgsConstructor
public class InteractionQuestionAdminController {

    private final IInteractionQuestionService questionService;

    @ApiOperation("管理端分页查询互动问题")
    @GetMapping("page")
    public PageDTO<QuestionAdminVO> queryQuestionPage(QuestionAdminPageQuery query){
        return questionService.queryQuestionPageAdmin(query);
    }

    @PutMapping("/{id}/hidden/{hidden}")
    @ApiOperation("修改问题隐藏状态")
    public void hiddenQuestionAdmin(@PathVariable Long id,Boolean hidden){
        questionService.hiddenQuestionAdmin(id,hidden);
    }

    @GetMapping("/{id}")
    @ApiOperation("查询问题详情")
    public QuestionAdminVO queryQuestionAdminById(@PathVariable("id") Long id){
        return questionService.queryQuestionAdminById(id);
    }
}
