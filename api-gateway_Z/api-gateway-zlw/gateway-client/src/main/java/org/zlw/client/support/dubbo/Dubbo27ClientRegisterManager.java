package org.zlw.client.support.dubbo;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.spring.ServiceBean;
import org.apache.dubbo.config.spring.context.event.ServiceBeanExportedEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.zlw.client.core.ApiAnnotationScanner;
import org.zlw.client.core.ApiProperties;
import org.zlw.client.support.AbstractClientRegisterManager;
import org.zlw.common.config.ServiceDefinition;
import org.zlw.common.config.ServiceInstance;
import org.zlw.common.utils.NetUtils;
import org.zlw.common.utils.TimeUtil;

import java.util.HashSet;
import java.util.Set;

import static org.zlw.common.constants.BasicConst.COLON_SEPARATOR;
import static org.zlw.common.constants.GatewayConst.DEFAULT_WEIGHT;

@Slf4j
public class Dubbo27ClientRegisterManager extends AbstractClientRegisterManager implements ApplicationListener<ApplicationEvent> {

    private Set<Object> set = new HashSet<>();

    public Dubbo27ClientRegisterManager(ApiProperties apiProperties) {
        super(apiProperties);
    }

    @Override
    public void onApplicationEvent(ApplicationEvent applicationEvent) {
//ServiceBeanExportedEvent 类的目的是用于通知应用程序某个服务 bean 已经成功地被导出，并且可以获取到这个服务 bean 的引用。
        if (applicationEvent instanceof ServiceBeanExportedEvent) {
            try {
                /**
                 * 用于返回与事件相关联的服务bean对象。通常情况下，
                 * 这个对象包含了关于被导出的服务bean的相关信息，比如其名称、版本、接口等。
                 */
                ServiceBean serviceBean = ((ServiceBeanExportedEvent) applicationEvent).getServiceBean();
                doRegisterDubbo(serviceBean);
            } catch (Exception e) {
                log.error("doRegisterDubbo error", e);
                throw new RuntimeException(e);
            }
        } else if (applicationEvent instanceof ApplicationStartedEvent) {
            log.info("dubbo api started");
        }
    }

    private void doRegisterDubbo(ServiceBean serviceBean) {
        Object bean = serviceBean.getRef();//获取服务实例

        if (set.contains(bean)) {
            return;
        }

        ServiceDefinition serviceDefinition = ApiAnnotationScanner.getInstance().scanner(bean, serviceBean);

        if (serviceDefinition == null) {
            return;
        }

        serviceDefinition.setEnvType(getApiProperties().getEnv());

        //服务实例
        ServiceInstance serviceInstance = new ServiceInstance();
        String localIp = NetUtils.getLocalIp();
        int port = serviceBean.getProtocol().getPort();
        String serviceInstanceId = localIp + COLON_SEPARATOR + port;
        String uniqueId = serviceDefinition.getUniqueId();
        String version = serviceDefinition.getVersion();

        serviceInstance.setServiceInstanceId(serviceInstanceId);
        serviceInstance.setUniqueId(uniqueId);
        serviceInstance.setIp(localIp);
        serviceInstance.setPort(port);
        serviceInstance.setRegisterTime(TimeUtil.currentTimeMillis());
        serviceInstance.setVersion(version);
        serviceInstance.setWeight(DEFAULT_WEIGHT);

        register(serviceDefinition, serviceInstance);
    }
}
