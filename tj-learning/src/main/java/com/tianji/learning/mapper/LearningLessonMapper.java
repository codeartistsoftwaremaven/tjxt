package com.tianji.learning.mapper;

import com.tianji.learning.domain.po.LearningLesson;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * <p>
 * 学生课程表 Mapper 接口
 * </p>
 *
 * @author Zhihong
 * @since 2025-11-26
 */
public interface LearningLessonMapper extends BaseMapper<LearningLesson> {

    Integer queryTotalPlan(@PathVariable Long userId);
}
