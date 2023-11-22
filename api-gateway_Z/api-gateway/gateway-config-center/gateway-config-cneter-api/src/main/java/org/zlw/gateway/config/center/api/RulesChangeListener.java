package org.zlw.gateway.config.center.api;

import org.zlw.common.config.Rule;

import java.util.List;

public interface RulesChangeListener {
    void onRulesChange(List<Rule> rules);
}
