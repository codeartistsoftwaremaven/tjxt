package com.tianji.learning.service;

import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.po.InteractionReply;
import com.baomidou.mybatisplus.extension.service.IService;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;

import javax.validation.Valid;

/**
 * <p>
 * 互动问题的回答或评论 服务类
 * </p>
 *
 * @author Zhihong
 * @since 2025-12-03
 */
public interface IInteractionReplyService extends IService<InteractionReply> {

    void saveReply(@Valid ReplyDTO dto);

    PageDTO<ReplyVO> queryReplyVoPage(ReplyPageQuery query);

    PageDTO<ReplyVO> queryReplyVoPageAdmin(ReplyPageQuery query);

    void hiddenReplyAdmin(Long id, Boolean hidden);

    ReplyVO queryAdminReplyById(Long id);
}
