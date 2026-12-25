package com.zhuazhua.common;

import org.springframework.util.StringUtils;

/** 城市名归一化与地址城市提取工具，统一多模块口径。 */
public final class CityUtils {
    private CityUtils() {
    }

    /** 去掉首尾空白及末尾的「市」，例如「北京市」->「北京」。 */
    public static String normalize(String city) {
        if (!StringUtils.hasText(city)) {
            return "";
        }
        String s = city.trim();
        return s.endsWith("市") && s.length() > 1 ? s.substring(0, s.length() - 1) : s;
    }

    /** 从救助站地址解析城市简称：如「武汉市洪山区…」→「武汉」、「北京市朝阳区…」→「北京」。 */
    public static String cityOfAddress(String address) {
        if (!StringUtils.hasText(address)) {
            return null;
        }
        String s = address.trim();
        int prov = s.indexOf('省');
        if (prov >= 0 && prov < s.length() - 1) {
            s = s.substring(prov + 1);
        } else {
            int auto = s.indexOf("自治区");
            if (auto >= 0 && auto < s.length() - 3) {
                s = s.substring(auto + 3);
            }
        }
        int city = s.indexOf('市');
        if (city >= 1 && city <= 8) {
            return s.substring(0, city);
        }
        int zz = s.indexOf("自治州");
        if (zz >= 1 && zz <= 6) {
            return s.substring(0, zz);
        }
        int dq = s.indexOf("地区");
        if (dq >= 1 && dq <= 6) {
            return s.substring(0, dq);
        }
        return null;
    }
}
