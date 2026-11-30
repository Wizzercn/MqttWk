/**
 * Copyright (c) 2018, Mr.Wang (recallcode@aliyun.com) All rights reserved.
 */

package cn.wizzer.iot.mqtt.server.broker.protocol;

import cn.wizzer.iot.mqtt.server.common.subscribe.ISubscribeStoreService;
import io.netty.channel.Channel;
import io.netty.handler.codec.mqtt.*;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * UNSUBSCRIBE连接处理
 */
public class UnSubscribe {

	private static final Logger LOGGER = LoggerFactory.getLogger(UnSubscribe.class);

	private ISubscribeStoreService subscribeStoreService;

	public UnSubscribe(ISubscribeStoreService subscribeStoreService) {
		this.subscribeStoreService = subscribeStoreService;
	}

	public void processUnSubscribe(Channel channel, MqttUnsubscribeMessage msg) {
		List<String> topicFilters = msg.payload().topics();
		String clientId = (String) channel.attr(AttributeKey.valueOf("clientId")).get();
		boolean mqtt5 = Boolean.TRUE.equals(channel.attr(Connect.MQTT_5_CONNECTION).get());
		short[] reasons = new short[topicFilters.size()];
		for (int i = 0; i < topicFilters.size(); i++) {
			String topicFilter = topicFilters.get(i);
			if (mqtt5 && !subscribeStoreService.contains(topicFilter, clientId)) {
				reasons[i] = 0x11;
				continue;
			}
			subscribeStoreService.remove(topicFilter, clientId);
			LOGGER.debug("UNSUBSCRIBE - clientId: {}, topicFilter: {}", clientId, topicFilter);
		}
		MqttUnsubAckMessage unsubAckMessage = (MqttUnsubAckMessage) MqttMessageFactory.newMessage(
			new MqttFixedHeader(MqttMessageType.UNSUBACK, false, MqttQoS.AT_MOST_ONCE, false, 0),
			new MqttMessageIdAndPropertiesVariableHeader(msg.variableHeader().messageId(), MqttProperties.NO_PROPERTIES),
			mqtt5 ? new MqttUnsubAckPayload(reasons) : null);
		channel.writeAndFlush(unsubAckMessage);
	}

}
