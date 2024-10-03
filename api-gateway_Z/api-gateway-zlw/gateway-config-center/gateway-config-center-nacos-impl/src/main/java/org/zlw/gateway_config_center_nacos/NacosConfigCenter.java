package org.zlw.gateway_config_center_nacos;

import com.alibaba.fastjson.JSON;
import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.exception.NacosException;
import lombok.extern.slf4j.Slf4j;
import org.zlw.common.config.Rule;
import org.zlw.gateway_config_center_api.ConfigCenter;
import org.zlw.gateway_config_center_api.RulesChangeListener;

import java.util.List;
import java.util.concurrent.Executor;
/**
 * 这个类就用来实现我们配置中心的具体方法
 */
@Slf4j
public class NacosConfigCenter implements ConfigCenter {
    /**
     * 需要拉取的服务配置的DATA_ID 要求自定义，配置中心做标识
     */
    private static final String DATA_ID = "api-gateway";
    /**
     * 服务端地址
     */
    private String serverAddr;
    /**
     * 环境
     */
    private String env;
    /**
     * Nacos提供的与配置中心进行交互的接口
     */
    private ConfigService configService;

    @Override
    public void init(String serverAddr, String env) {
        this.serverAddr = serverAddr;
        this.env = env;

        try {
            configService = NacosFactory.createConfigService(serverAddr);
        } catch (NacosException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 实现订阅方法
     * @param listener  配置变更监听器
     */
    @Override
    public void subscribeRulesChange(RulesChangeListener listener) {
        try {
            //todo 配置
            //初始化通知 DATA_ID是自己定义的 返回值就是一个json
            String config = configService.getConfig(DATA_ID, env, 5000);
            //{"rules":[{}, {}]}  定义的规则：key：rules，value：数组Rule
            log.info("config from nacos: {}", config);
            List<Rule> rules = JSON.parseObject(config).getJSONArray("rules").toJavaList(Rule.class);
            //调用监听器 参数就是拿到的rules
            listener.onRulesChange(rules);
            //监听变化
            configService.addListener(DATA_ID, env, new Listener() {
                @Override
                public Executor getExecutor() {
                    return null;
                }
                @Override
                public void receiveConfigInfo(String configInfo) {
                    log.info("config from nacos: {}", configInfo);
                    List<Rule> rules = JSON.parseObject(configInfo).getJSONArray("rules")
                            .toJavaList(Rule.class);
                    listener.onRulesChange(rules);
                }
            });

        } catch (NacosException e) {
            throw new RuntimeException(e);
        }
    }
}
