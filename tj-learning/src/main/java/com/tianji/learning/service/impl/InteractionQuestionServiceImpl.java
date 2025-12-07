package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.cache.CategoryCache;
import com.tianji.api.client.course.CatalogueClient;
import com.tianji.api.client.course.CategoryClient;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.client.search.SearchClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.client.user.fallback.UserClientFallback;
import com.tianji.api.dto.course.CataSimpleInfoDTO;
import com.tianji.api.dto.course.CategoryBasicDTO;
import com.tianji.api.dto.course.CourseFullInfoDTO;
import com.tianji.api.dto.course.CourseSimpleInfoDTO;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.StringUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;
import com.tianji.learning.domain.query.QuestionPageQuery;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.service.IInteractionQuestionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.learning.service.IInteractionReplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动提问的问题表 服务实现类
 * </p>
 *
 * @author Zhihong
 * @since 2025-12-03
 */
@Service
@RequiredArgsConstructor
public class InteractionQuestionServiceImpl extends ServiceImpl<InteractionQuestionMapper, InteractionQuestion> implements IInteractionQuestionService {

    private final InteractionReplyMapper replyMapper;
    private final UserClient userClient;
    private final CourseClient courseClient;
    private final SearchClient searchClient;
    private final CatalogueClient catalogueClient;
    private final CategoryClient categoryClient;
    private final CategoryCache categoryCache;
    private final IInteractionReplyService replyService;

    @Override
    public void saveQuestion(QuestionFormDTO questionDTO) {
        //1.查询用户信息
        Long userId = UserContext.getUser();
        //2.数据封装
        InteractionQuestion question = BeanUtils.copyBean(questionDTO, InteractionQuestion.class);
        question.setUserId(userId);
        //3.写入数据库
        save(question);
    }

    @Override
    public PageDTO<QuestionVO> queryQuestionPage(QuestionPageQuery query) {
        // 1.参数校验，课程id和小节id不能都为空
        Long courseId = query.getCourseId();
        Long sectionId = query.getSectionId();
        if (courseId == null && sectionId == null) {
            throw new BadRequestException("课程id和小节id不能都为空");
        }
        // 2.分页查询
        Page<InteractionQuestion> page = lambdaQuery()
                .select(InteractionQuestion.class, info -> !info.getProperty().equals("description"))
                .eq(query.getOnlyMine(), InteractionQuestion::getUserId, UserContext.getUser())
                .eq(courseId != null, InteractionQuestion::getCourseId, courseId)
                .eq(sectionId != null, InteractionQuestion::getSectionId, sectionId)
                .eq(InteractionQuestion::getHidden, false)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionQuestion> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
            return PageDTO.empty(page);
        }
        // 3.根据id查询提问者和最近一次回答的信息
        Set<Long> userIds = new HashSet<>();
        Set<Long> answerIds = new HashSet<>();
        // 3.1.得到问题当中的提问者id和最近一次回答的id
        for (InteractionQuestion q : records) {
            if(!q.getAnonymity()) { // 只查询非匿名的问题
                userIds.add(q.getUserId());
            }
            answerIds.add(q.getLatestAnswerId());
        }
        // 3.2.根据id查询最近一次回答
        answerIds.remove(null);
        Map<Long, InteractionReply> replyMap = new HashMap<>(answerIds.size());
        if(CollUtils.isNotEmpty(answerIds)) {
            List<InteractionReply> replies = replyMapper.selectBatchIds(answerIds);
            for (InteractionReply reply : replies) {
                replyMap.put(reply.getId(), reply);
                if(!reply.getAnonymity()){ // 匿名用户不做查询
                    userIds.add(reply.getUserId());
                }
            }
        }

        // 3.3.根据id查询用户信息（提问者）
        userIds.remove(null);
        Map<Long, UserDTO> userMap = new HashMap<>(userIds.size());
        if(CollUtils.isNotEmpty(userIds)) {
            List<UserDTO> users = userClient.queryUserByIds(userIds);
            userMap = users.stream()
                    .collect(Collectors.toMap(UserDTO::getId, u -> u));
        }

        // 4.封装VO
        List<QuestionVO> voList = new ArrayList<>(records.size());
        for (InteractionQuestion r : records) {
            // 4.1.将PO转为VO
            QuestionVO vo = BeanUtils.copyBean(r, QuestionVO.class);
            vo.setUserId(null);
            voList.add(vo);
            // 4.2.封装提问者信息
            if(!r.getAnonymity()){
                UserDTO userDTO = userMap.get(r.getUserId());
                if (userDTO != null) {
                    vo.setUserId(userDTO.getId());
                    vo.setUserName(userDTO.getName());
                    vo.setUserIcon(userDTO.getIcon());
                }
            }

            // 4.3.封装最近一次回答的信息
            InteractionReply reply = replyMap.get(r.getLatestAnswerId());
            if (reply != null) {
                vo.setLatestReplyContent(reply.getContent());
                if(!reply.getAnonymity()){// 匿名用户直接忽略
                    UserDTO user = userMap.get(reply.getUserId());
                    if(user!=null) {
                        vo.setLatestReplyUser(user.getName());
                    }
                }

            }
        }

        return PageDTO.of(page, voList);
    }

    @Override
    public QuestionVO queryQuestionById(Long id) {
        //1.根据id查询数据
        InteractionQuestion question = getById(id);
        //2.校验数据
        if(question==null || question.getHidden()){
            return null;
        }
        //3.查询提问者信息
        UserDTO user=null;
        if(!question.getAnonymity()){
            user=userClient.queryUserById(question.getUserId());
        }
        //4.封装VO
        QuestionVO vo = BeanUtils.copyBean(question, QuestionVO.class);
        if(user!=null){
            vo.setUserName(user.getName());
            vo.setUserIcon(user.getIcon());
        }
        return vo;
    }

    @Override
    public PageDTO<QuestionAdminVO> queryQuestionPageAdmin(QuestionAdminPageQuery query) {
        //1.处理课程名称，得到课程id
        List<Long> courseIds=null;
        if(StringUtils.isNotBlank(query.getCourseName())){
            courseIds=searchClient.queryCoursesIdByName(query.getCourseName());
            if(CollUtils.isEmpty(courseIds)){
                return PageDTO.empty(0L,0L);
            }
        }
        //2.分页查询
        Integer status = query.getStatus();
        LocalDateTime begin = query.getBeginTime();
        LocalDateTime end = query.getEndTime();
        Page<InteractionQuestion> page = lambdaQuery()
                .in(courseIds != null, InteractionQuestion::getCourseId, courseIds)
                .eq(status != null, InteractionQuestion::getStatus, status)
                .gt(begin != null, InteractionQuestion::getCreateTime, begin)
                .lt(end != null, InteractionQuestion::getCreateTime, end)
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionQuestion> records = page.getRecords();
        if(CollUtils.isEmpty(records)){
            return  PageDTO.empty(page);
        }

        //3.准备VO需要的数据:用户数据，课程数据，章节数据
        Set<Long> userIds=new HashSet<>();
        Set<Long> cIds=new HashSet<>();
        Set<Long> cataIds=new HashSet<>();
        //3.1.获取各种数据的id集合
        for (InteractionQuestion q : records) {
            userIds.add(q.getUserId());
            cIds.add(q.getCourseId());
            cataIds.add(q.getChapterId());
            cataIds.add(q.getSectionId());
        }
        //3.2.根据id查询用户
        List<UserDTO> users = userClient.queryUserByIds(userIds);
        Map<Long,UserDTO> userMap=new HashMap<>(users.size());
        if(CollUtils.isNotEmpty(users)){
            userMap = users.stream().collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        
        //3.3.根据id查询课程
        List<CourseSimpleInfoDTO> cInfos = courseClient.getSimpleInfoList(cIds);
        Map<Long,CourseSimpleInfoDTO> cInfoMap=new HashMap<>(cInfos.size());
        if(CollUtils.isNotEmpty(cInfos)){
            cInfoMap = cInfos.stream().collect(Collectors.toMap(CourseSimpleInfoDTO::getId, c -> c));
        }
        
        //3.4.根据id查询章节
        List<CataSimpleInfoDTO> catas = catalogueClient.batchQueryCatalogue(cataIds);
        Map<Long,String> cataMap=new HashMap<>(catas.size());
        if(CollUtils.isNotEmpty(catas)){
            cataMap = catas.stream().collect(Collectors.toMap(CataSimpleInfoDTO::getId, CataSimpleInfoDTO::getName));
        }

        //4.封装VO
        List<QuestionAdminVO> voList=new ArrayList<>(records.size());
        for (InteractionQuestion q : records) {
            //4.1.将PO转为VO,属性拷贝
            QuestionAdminVO vo = BeanUtils.copyBean(q, QuestionAdminVO.class);
            voList.add( vo);
            //4.2.用户信息
            UserDTO user = userMap.get(q.getUserId());
            if(user!=null){
                vo.setUserName(user.getName());
            }
            //4.3课程信息以及分类信息
            CourseSimpleInfoDTO cInfo = cInfoMap.get(q.getCourseId());
            if(cInfo!=null){
                vo.setCourseName(cInfo.getName());
                vo.setCategoryName(categoryCache.getCategoryNames(cInfo.getCategoryIds()));
            }
            //4.4.章节信息
            vo.setChapterName(cataMap.getOrDefault(q.getChapterId(),""));
            vo.setSectionName(cataMap.getOrDefault(q.getSectionId(), ""));
        }
        return PageDTO.of(page, voList);
    }

    @Override
    public void updateQuestion(Long id, QuestionFormDTO dto) {
        //controller的请求参数里面没有加@ValidAted,需要自己校验
        //校验
        if(StringUtils.isBlank(dto.getTitle())
                || StringUtils.isBlank(dto.getDescription())
                || dto.getAnonymity()==null){
            throw new BizIllegalException("非法参数");
        }
        //校验id
        InteractionQuestion question = getById(id);
        if(question==null){
            throw new BizIllegalException("互动问题不存在");
        }
        //修改只能修改自己的互动问题
        Long userId = UserContext.getUser();
        if(!userId.equals(question.getUserId())){
            throw new BadRequestException("不能修改其他人的问题");
        }
        //dto转po
        question.setTitle(dto.getTitle());
        question.setDescription(dto.getDescription());
        question.setAnonymity(dto.getAnonymity());
        //修改
        updateById(question);
    }

    @Override
    public void removeQuestion(Long id) {
        //1.查询问题
        InteractionQuestion question = getById(id);
        if(question==null){
            throw new BizIllegalException("互动问题不存在");
        }
        //2.判断是否是当前用户提问
        Long userId = UserContext.getUser();
        if(!userId.equals(question.getUserId())){
            //不是当前用户，删除失败
            throw new BadRequestException("不能删除其他用户的问题");
        }
        //3.删除问题
        removeById(id);
        //4.删除问题下的回答和所有评论
        LambdaQueryWrapper<InteractionReply> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InteractionReply::getQuestionId, id);
        replyService.remove( wrapper);
    }

    @Override
    public void hiddenQuestionAdmin(Long id,Boolean hidden) {
        //1.查询问题
        InteractionQuestion question = getById(id);
        if(question==null){
            throw new BadRequestException("互动问题不存在");
        }
        //2.设置问题状态
        question.setHidden(hidden);
        //3.更新问题
        updateById(question);
    }

    @Override
    public QuestionAdminVO queryQuestionAdminById(Long id) {
        //1.校验
        if(id==null){
            throw new BadRequestException("互动问题id不能为空");
        }
        //2.查询互动问题，根据主键查询
        InteractionQuestion question = getById(id);
        if(question==null){
            throw new BadRequestException("互动问题不存在");
        }
        //3.封装vo
        QuestionAdminVO vo = BeanUtils.copyBean(question, QuestionAdminVO.class);
        //4.远程调用用户服务，获取用户信息
        UserDTO user = userClient.queryUserById(question.getUserId());
        if(user!=null){
            vo.setUserName(user.getName());
            vo.setUserIcon(user.getIcon());
        }
        //5.远程调用课程服务，获取信息课程
        CourseFullInfoDTO cInfo = courseClient.getCourseInfoById(question.getCourseId(),false,false);
        if(cInfo!=null){
            vo.setCourseName(cInfo.getName());
            //获取教师姓名
            List<Long> teacherIds=cInfo.getTeacherIds();
            if(CollUtils.isNotEmpty(teacherIds)){
                List<UserDTO> teachers = userClient.queryUserByIds(teacherIds);
                if(CollUtils.isNotEmpty(teachers)){
                    vo.setTeacherName(teachers.stream()
                            .map(UserDTO::getName)
                            .collect(Collectors.joining("/")));
                }
            }
            //获取分类名称
            vo.setCategoryName(categoryCache.getCategoryNames(cInfo.getCategoryIds()));
        }
        //6.调用课程服务，获取章节信息
        Set<Long> chapterAndSectionIds=new HashSet<>();
        chapterAndSectionIds.add(question.getChapterId());
        chapterAndSectionIds.add(question.getSectionId());
        List<CataSimpleInfoDTO> cataInfo = catalogueClient.batchQueryCatalogue(chapterAndSectionIds);
        if(CollUtils.isEmpty(cataInfo)){
            throw new BizIllegalException("课程没有章节或节");
        }
        Map<Long,String> cataMap=cataInfo.stream()
                .collect(Collectors.toMap(CataSimpleInfoDTO::getId,c -> c.getName()));
        vo.setChapterName(cataMap.get(question.getChapterId()));
        vo.setSectionName(cataMap.get(question.getSectionId()));
        //7.查看完成，将问题标记为查看
        vo.setStatus(QuestionStatus.CHECKED.getValue());
        updateById(question);
        //8.返回vo
        return vo;
    }
}
