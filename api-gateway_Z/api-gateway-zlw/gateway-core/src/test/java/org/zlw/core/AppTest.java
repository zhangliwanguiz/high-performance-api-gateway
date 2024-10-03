//import io.netty.channel.ChannelHandlerContext;
//import org.zlw.common.rule.Rule;
//import org.zlw.common.utils.AssertUtil;
//import org.zlw.core.context.GatewayContext;
//import org.zlw.core.request.GatewayRequest;
//
//public static class Builder{
//    //协议
//    private String protocol;
//    //netty的上下文
//    private ChannelHandlerContext nettyCtx;
//    //网关请求对象
//    private GatewayRequest request;
//    //规则
//    private Rule rule;
//    //是否长链接
//    private boolean keepAlive;
//
//    public  Builder(){
//
//    }
//
//    public GatewayContext build(){
//        AssertUtil.notNull(protocol,"protocol 不能为空");
//
//        AssertUtil.notNull(nettyCtx,"nettyCtx 不能为空");
//
//        AssertUtil.notNull(request,"request 不能为空");
//
//        AssertUtil.notNull(rule,"rule 不能为空");
//        return new GatewayContext(protocol,nettyCtx,keepAlive,request,rule);
//    }
//
//}