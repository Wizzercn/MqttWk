/**
 * Copyright (c) 2018, Mr.Wang (recallcode@aliyun.com) All rights reserved.
 */

package cn.wizzer.iot.mqtt.server.broker.internal;

import cn.wizzer.iot.mqtt.server.broker.protocol.ProtocolProcess;
import io.netty.handler.codec.mqtt.MqttQoS;
import org.nutz.ioc.loader.annotation.Inject;
import org.nutz.ioc.loader.annotation.IocBean;

@IocBean
public class InternalSendServer {
    @Inject
    private ProtocolProcess protocolProcess;

    public void sendPublishMessage(String clientId, String topic, MqttQoS qos, byte[] payload,
                                   boolean retain, boolean dup, boolean origin) {
        protocolProcess.publish().sendPublishMessage(clientId, topic, qos, payload, retain, dup, origin);
    }
}
