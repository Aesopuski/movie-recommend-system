package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.UserHistory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserHistoryMapper extends BaseMapper<UserHistory> {
}