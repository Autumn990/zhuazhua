package com.zhuazhua.module.mall.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhuazhua.module.mall.entity.FlashActivity;
import org.apache.ibatis.annotations.Update;

public interface FlashActivityMapper extends BaseMapper<FlashActivity> {
    /** 数据库乐观锁扣减：stock > 0 才会生效，影响行数为 0 即库存不足。 */
    @Update("UPDATE flash_activity SET stock = stock - 1 WHERE id = #{id} AND stock > 0")
    int deductStock(Long id);

    /** 取消订单回补 DB 库存，不超过 total_stock。 */
    @Update("UPDATE flash_activity SET stock = LEAST(stock + 1, total_stock) WHERE id = #{id}")
    int restoreStock(Long id);
}
