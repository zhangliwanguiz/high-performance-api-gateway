package org.zlw.core;

/**
 * 组件生命周期
 * 核心方法
 */
public interface LifeCycle {
    /**
     * c初始化
     */
    void init();
    /**
     * 启动
     */
    void start();
    /**
     * 关闭
     */
    void shutdown();
}
