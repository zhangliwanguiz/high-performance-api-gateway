package org.zlw.gateway_config_center_api;
/**
 * 配置中心接口方法
 */

public interface ConfigCenter {
    /**
     * 初始化配置中心配置
     * @param serverAddr  配置中心地址
     * @param env 环境
     */
    void init(String serverAddr, String env);

    /**
     * 将规则变更
     * 订阅配置中心配置变更
     * @param listener  配置变更监听器
     */
    void subscribeRulesChange(RulesChangeListener listener);//入参是我们的监听器
}
