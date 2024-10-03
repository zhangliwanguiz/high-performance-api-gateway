package org.zlw.client.support.springmvc;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.zlw.client.core.ApiAnnotationScanner;
import org.zlw.client.core.ApiProperties;
import org.zlw.client.support.AbstractClientRegisterManager;
import org.zlw.common.config.ServiceDefinition;
import org.zlw.common.config.ServiceInstance;
import org.zlw.common.utils.NetUtils;
import org.zlw.common.utils.TimeUtil;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.zlw.common.constants.BasicConst.COLON_SEPARATOR;
import static org.zlw.common.constants.GatewayConst.DEFAULT_WEIGHT;

@Slf4j
@Component//自己加入的

public class SpringMVCClientRegisterManager extends AbstractClientRegisterManager implements ApplicationListener<ApplicationEvent>, ApplicationContextAware {
    /**
     * 上下文:spring
     */
    private ApplicationContext applicationContext;

//    @Autowired spring
    /**
     * spring  配置，自己注入
     */
    @Autowired
    private ServerProperties serverProperties;

    private Set<Object> set = new HashSet<>();

    public SpringMVCClientRegisterManager(ApiProperties apiProperties) {
        super(apiProperties);
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    /**
     * 回调
     * @param applicationEvent
     * Spring应用程序已经启动完毕。
     *
     */
    @Override
    public void onApplicationEvent(ApplicationEvent applicationEvent) {
        if (applicationEvent instanceof ApplicationStartedEvent) {
            try {
                /**
                 * 具体操作
                 * 服务的一些信息注册到注册中心
                 */
                doRegisterSpringMvc();
            } catch (Exception e) {
                log.error("doRegisterSpringMvc error", e);
                throw new RuntimeException(e);
            }

            log.info("springmvc api started");
        }
    }


    private void doRegisterSpringMvc() {
        /**
         * 用来存储从应用程序上下文中获取的所有 RequestMappingHandlerMapping 类型的 bean。
         * bean名称：实例
         * controll
         */
        Map<String, RequestMappingHandlerMapping>  allRequestMappings =
                BeanFactoryUtils.beansOfTypeIncludingAncestors(applicationContext,//
                RequestMappingHandlerMapping.class, true, false);
        //获取上下文的bean
/**
 * 获取上下文的bean
 * 方法
 */
        for (RequestMappingHandlerMapping handlerMapping : allRequestMappings.values()) {
            /**
             *
             *这行代码的意思是从 handlerMapping 中获取所有的处理程序方法，
             *并将它们存储在一个 Map<RequestMappingInfo, HandlerMethod> 类型的变量 handlerMethods 中。
             */
            Map<RequestMappingInfo, HandlerMethod> handlerMethods = handlerMapping.getHandlerMethods();
            for (Map.Entry<RequestMappingInfo, HandlerMethod> me : handlerMethods.entrySet()) {
                /**
                 * 通过 handlerMethod.getBeanType() 方法获取到该方法所属的类的类型，即 UserController.class。
                 * 所以，当代码执行 Class<?> clazz = handlerMethod.getBeanType(); 时，
                 * clazz 变量将会引用 UserController.class，从而表示处理该请求的方法所属的类。
                 */
                HandlerMethod handlerMethod = me.getValue();
                Class<?> clazz = handlerMethod.getBeanType();
/**
 * 获取到控制器类的实例后，我们可以像操作任何其他普通的 Java 对象一样，对其进行操作
 *
 */
                Object bean = applicationContext.getBean(clazz);
/**
 * set
 */
                if (set.contains(bean)) {
                    continue;
                }
/**
 * 进行注解扫描，如ApiServices,Apilnvoker注解,
 * 将扫描到的注解信息封装到 ServiceDefinition 对象中，并设置一些默认值，如环境类型、版本号等。
 */
                ServiceDefinition serviceDefinition = ApiAnnotationScanner.getInstance().scanner(bean);
///如果扫描到的注解信息为空，则跳过当前循环
                if (serviceDefinition == null) {
                    continue;
                }
///环境类型，
                serviceDefinition.setEnvType(getApiProperties().getEnv());

                //服务实例
                ServiceInstance serviceInstance = new ServiceInstance();

                String localIp = NetUtils.getLocalIp();//本地ip
                int port = serverProperties.getPort();//端口
                String serviceInstanceId = localIp + COLON_SEPARATOR + port;//实例id
                String uniqueId = serviceDefinition.getUniqueId();//唯一id
                String version = serviceDefinition.getVersion();//版本

                serviceInstance.setServiceInstanceId(serviceInstanceId);
                serviceInstance.setUniqueId(uniqueId);
                serviceInstance.setIp(localIp);
                serviceInstance.setPort(port);
                serviceInstance.setRegisterTime(TimeUtil.currentTimeMillis());//注册时间
                serviceInstance.setVersion(version);
                serviceInstance.setWeight(DEFAULT_WEIGHT);//默认权重
System.out.println("XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX扫描注册服务");
//注册的时候把灰度的服务实例注册到注册中心
                if (getApiProperties().isGray()) {
                    serviceInstance.setGray(true);//灰度
                }

                //注册
                register(serviceDefinition, serviceInstance);
            }

        }
    }
}
