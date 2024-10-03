package org.zlw.gateway_config_center_api;


import org.zlw.common.config.Rule;

import java.util.List;

/**
 * 规则变更监听器
 */
public interface RulesChangeListener {
    /**
     * 入参是我们的规则
     * 回调
     * 规则变更时调用此方法 对规则进行更新
     * @param rules 新规则
     */
    void onRulesChange(List<Rule> rules);
}
