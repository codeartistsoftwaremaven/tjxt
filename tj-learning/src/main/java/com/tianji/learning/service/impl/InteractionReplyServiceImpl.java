package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.IInteractionReplyService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动问题的回答或评论 服务实现类
 * </p>
 *
 * @author Zhihong
 * @since 2025-12-03
 */
@Service
@RequiredArgsConstructor
public class InteractionReplyServiceImpl extends ServiceImpl<InteractionReplyMapper, InteractionReply> implements IInteractionReplyService {

    private final InteractionQuestionMapper questionMapper;
    private final UserClient userClient;

    @Override
    public void saveReply(ReplyDTO dto) {
        //1.获取当前登录用户的Id
        Long userId = UserContext.getUser();
        //2.保存回答或者评论
        InteractionReply reply = BeanUtils.copyBean(dto, InteractionReply.class);
        reply.setUserId(userId);
        save(reply);

        InteractionQuestion question = questionMapper.selectById(reply.getQuestionId());
        //3.判断是否是回答 dto.answerId为空就是回答，不为空就是评论
        if(dto.getAnswerId()!=null){
            //是评论，累加评论下的评论次数
            InteractionReply answerInfo = getById(dto.getAnswerId());
            answerInfo.setReplyTimes(answerInfo.getReplyTimes()+1);
            updateById(answerInfo);
        }else{
            //是回答，累加回答的评论次数
            question.setLatestAnswerId(reply.getId());
            question.setAnswerTimes(question.getAnswerTimes()+1);
        }
        //4.判断是否是学术提交
        if(dto.getIsStudent()){
           question.setStatus(QuestionStatus.UN_CHECK);
        }
        //5.更新
        questionMapper.updateById(question);
    }

    @Override
    public PageDTO<ReplyVO> queryReplyVoPage(ReplyPageQuery query) {
        //1.校验questionId和answerId是否为空
        if(query.getQuestionId()==null && query.getAnswerId()== null){
            throw new BadRequestException("问题id和回答id不能为空");
        }
        //2.分页查询interaction_reply表
        Page<InteractionReply> page = lambdaQuery()
                .eq(query.getQuestionId() != null, InteractionReply::getQuestionId, query.getQuestionId())
                .eq(InteractionReply::getAnswerId, query.getAnswerId() == null ? 0L : query.getAnswerId())
                .eq(InteractionReply::getHidden, false)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionReply> records = page.getRecords();
        if(CollUtils.isEmpty( records)){
            return PageDTO.empty(0L,0L);
        }
        //3.补全其他数据
        Set<Long> uids=new HashSet<>();
        Set<Long> targetReplyIds=new HashSet<>();
        for (InteractionReply record : records) {
            if (!record.getAnonymity()) {
                uids.add(record.getUserId());
                uids.add(record.getTargetReplyId());
            }
            if(record.getTargetReplyId()!=null && record.getTargetReplyId()>0){
                targetReplyIds.add(record.getTargetReplyId());
            }
        }
        //4.查询目标回复，如果目标回复不是匿名
        if(targetReplyIds.size()>0){
            List<InteractionReply> targetReplies = listByIds(targetReplyIds);
            Set<Long> targetUserIds = targetReplies.stream()
                    .filter(Predicate.not(InteractionReply::getAnonymity))
                    .map(InteractionReply::getUserId)
                    .collect(Collectors.toSet());
            uids.addAll(targetUserIds);
        }
        List<UserDTO> userDTOList = userClient.queryUserByIds(uids);
        Map<Long,UserDTO> userDTOMap=new HashMap<>();
        if(userDTOList!=null){
            userDTOMap=userDTOList.stream()
                    .collect(Collectors.toMap(UserDTO::getId,c -> c));
        }
        //5.封装vo返回
        List<ReplyVO> voList=new ArrayList<>();
        for (InteractionReply record : records) {
            ReplyVO vo = BeanUtils.copyBean(record, ReplyVO.class);
            if(!record.getAnonymity()){
                UserDTO userDTO = userDTOMap.get(record.getUserId());
                if(userDTO!=null){
                    vo.setUserName(userDTO.getName());
                    vo.setUserIcon(userDTO.getIcon());
                    vo.setUserType(userDTO.getType());
                }
            }
            UserDTO targetUserDTO = userDTOMap.get(record.getTargetReplyId());
            if(targetUserDTO!=null){
                vo.setTargetUserName(targetUserDTO.getName());
            }
            voList.add(vo);
        }
        return PageDTO.of(page,voList);
    }

    @Override
    public PageDTO<ReplyVO> queryReplyVoPageAdmin(ReplyPageQuery query) {
        return queryReplyVoPage(query);
    }

    @Override
    public void hiddenReplyAdmin(Long id, Boolean hidden) {
        //1.根据查询问答或评论
        InteractionReply reply = lambdaQuery()
                .eq(InteractionReply::getId, id)
                .one();
        if(reply==null){
            throw new BadRequestException("问答或评论不存在");
        }
        //2.显示或隐藏
        reply.setHidden(hidden);
        updateById(reply);
        //3.设置该评论上级的数量变化
        int num=hidden?-1:1;
        if(reply.getAnswerId()==0){
            //说明上级是评论
            InteractionReply answer = lambdaQuery()
                    .eq(InteractionReply::getAnswerId, id)
                    .one();
            answer.setReplyTimes(answer.getReplyTimes()+num);
            return;
        }
        //4.说明上级是回答
        InteractionQuestion question = questionMapper.selectById(reply.getQuestionId());
        question.setAnswerTimes(question.getAnswerTimes()+num);
        questionMapper.updateById(question);
    }

    @Override
    public ReplyVO queryAdminReplyById(Long id) {
        //1.校验
        if(id==null){
            throw new BadRequestException("问答或评论id不能为空");
        }
        //2.查询回复
        InteractionReply reply = getById(id);
        if (reply == null) {
            throw new BadRequestException("问答或评论不存在");
        }
        //3.封装VO
        ReplyVO vo = BeanUtils.copyBean(reply, ReplyVO.class);
        //4.远程调用用户服务，获取用户信息
        UserDTO userDTO=userClient.queryUserById(reply.getUserId());
        if(userDTO!=null){
            vo.setUserIcon(userDTO.getIcon());
            vo.setUserName(userDTO.getName());
        }
        return vo;
    }
}
