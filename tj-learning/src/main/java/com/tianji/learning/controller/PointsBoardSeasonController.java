package com.tianji.learning.controller;


import com.tianji.learning.domain.po.PointsBoardSeason;
import com.tianji.learning.service.IPointsBoardSeasonService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * <p>
 *  前端控制器
 * </p>
 *
 * @author Zhihong
 * @since 2025-12-07
 */
@RestController
@RequestMapping("/points/season")
@RequiredArgsConstructor
@Api(tags="积分排行榜赛季接口")
public class PointsBoardSeasonController {

    private final IPointsBoardSeasonService iPointsBoardSeasonService;

    @GetMapping("/list")
    @ApiOperation("查询积分排行榜的赛季列表")
    public List<PointsBoardSeason> queryPointBoardSeasonList(){
        return iPointsBoardSeasonService.list();

    }
}
