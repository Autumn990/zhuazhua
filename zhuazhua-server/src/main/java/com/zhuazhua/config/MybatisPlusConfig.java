package com.zhuazhua.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.zhuazhua.security.UserHolder;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

@Configuration
public class MybatisPlusConfig {

    /** 带 shelter_id 列、需要按救助站隔离的业务表。 */
    private static final Set<String> SHELTER_TABLES = Set.of(
            "pet", "adoption_notice", "adoption_application", "mall_product",
            "flash_activity", "mall_order", "supply_order", "post_report", "daily_stat");

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor i = new MybatisPlusInterceptor();
        i.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(UserHolder.shelterScope());
            }

            @Override
            public String getTenantIdColumn() {
                return "shelter_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                // 非管理端请求（无 scope）或非隔离表不追加条件
                return UserHolder.shelterScope() == null || !SHELTER_TABLES.contains(tableName.toLowerCase());
            }
        }));
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(50L);
        i.addInnerInterceptor(pagination);
        return i;
    }
}
