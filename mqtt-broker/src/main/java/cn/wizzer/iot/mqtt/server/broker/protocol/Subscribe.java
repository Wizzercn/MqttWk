/**
 * Copyright (c) 2018, Mr.Wang (recallcode@aliyun.com) All rights reserved.
 */

package cn.wizzer.iot.mqtt.server.broker.protocol;

import cn.wizzer.iot.mqtt.server.common.subscribe.TopicFilter;
import cn.wizzer.iot.mqtt.server.common.message.DupPublishMessageStore;
import cn.wizzer.iot.mqtt.server.common.message.IDupPublishMessageStoreService;
import cn.hutool.core.util.StrUtil;
import cn.wizzer.iot.mqtt.server.common.message.IMessageIdService;
import cn.wizzer.iot.mqtt.server.common.message.IRetainMessageStoreService;
import cn.wizzer.iot.mqtt.server.common.message.RetainMessageStore;
import cn.wizzer.iot.mqtt.server.common.subscribe.ISubscribeStoreService;
import cn.wizzer.iot.mqtt.server.common.subscribe.SubscribeStore;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.handler.codec.mqtt.*;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * SUBSCRIBE连接处理
 */
public class Subscribe {

	private static final Logger LOGGER = LoggerFactory.getLogger(Subscribe.class);

	private ISubscribeStoreService subscribeStoreService;

	private IMessageIdService messageIdService;

	private IRetainMessageStoreService retainMessageStoreService;

	private final IDupPublishMessageStoreService pending;

	public Subscribe(ISubscribeStoreService subscribeStoreService, IMessageIdService messageIdService, IRetainMessageStoreService retainMessageStoreService, IDupPublishMessageStoreService pending) {
		this.pending = pending;
		this.subscribeStoreService = subscribeStoreService;
		this.messageIdService = messageIdService;
		this.retainMessageStoreService = retainMessageStoreService;
	}

	public void processSubscribe(Channel channel, MqttSubscribeMessage msg) {
		List<MqttTopicSubscription> topicSubscriptions = msg.payload().topicSubscriptions();
		boolean mqtt5 = Boolean.TRUE.equals(channel.attr(Connect.MQTT_5_CONNECTION).get());
		if (mqtt5 || this.validTopicFilter(topicSubscriptions)) {
			String clientId = (String) channel.attr(AttributeKey.valueOf("clientId")).get();
			List<Integer> mqttQoSList = new ArrayList<Integer>();
			List<MqttTopicSubscription> replay = new ArrayList<>();
			topicSubscriptions.forEach(topicSubscription -> {
				String topicFilter = topicSubscription.topicName();
				MqttQoS mqttQoS = topicSubscription.qualityOfService();
				if (mqtt5) {
					int failure = subscriptionFailure(msg, topicSubscription);
					if (failure != 0) {
						mqttQoSList.add(failure);
						return;
					}
				}
				MqttSubscriptionOption.RetainedHandlingPolicy policy = topicSubscription.option().retainHandling();
				if (policy == MqttSubscriptionOption.RetainedHandlingPolicy.SEND_AT_SUBSCRIBE ||
						(policy == MqttSubscriptionOption.RetainedHandlingPolicy.SEND_AT_SUBSCRIBE_IF_NOT_YET_EXISTS &&
								!subscribeStoreService.contains(topicFilter, clientId))) {
					replay.add(topicSubscription);
				}
				SubscribeStore subscribeStore = new SubscribeStore(clientId, topicFilter, mqttQoS.value());
				subscribeStore.setNoLocal(mqtt5 && topicSubscription.option().isNoLocal());
				subscribeStore.setRetainAsPublished(mqtt5 && topicSubscription.option().isRetainAsPublished());
				subscribeStoreService.put(topicFilter, subscribeStore);
				mqttQoSList.add(mqttQoS.value());
				LOGGER.debug("SUBSCRIBE - clientId: {}, topFilter: {}, QoS: {}", clientId, topicFilter, mqttQoS.value());
			});
			MqttSubAckMessage subAckMessage = (MqttSubAckMessage) MqttMessageFactory.newMessage(
				new MqttFixedHeader(MqttMessageType.SUBACK, false, MqttQoS.AT_MOST_ONCE, false, 0),
				MqttMessageIdVariableHeader.from(msg.variableHeader().messageId()),
				new MqttSubAckPayload(mqttQoSList));
			channel.writeAndFlush(subAckMessage);
			// 发布保留消息
			replay.forEach(topicSubscription -> {
				String topicFilter = topicSubscription.topicName();
				MqttQoS mqttQoS = topicSubscription.qualityOfService();
				this.sendRetainMessage(channel, clientId, topicFilter, mqttQoS, topicSubscription.option().isNoLocal());
			});
		} else {
			channel.close();
		}
	}

	private int subscriptionFailure(MqttSubscribeMessage msg, MqttTopicSubscription subscription) {
		String filter = subscription.topicName();
		if (msg.idAndPropertiesVariableHeader().properties().getProperty(
				MqttProperties.MqttPropertyType.SUBSCRIPTION_IDENTIFIER.value()) != null) return 0xA1;
		if (filter.startsWith("$share/")) return 0x9E;
		if (!TopicFilter.valid(filter)) return 0x8F;
		return 0;
	}

	private boolean validTopicFilter(List<MqttTopicSubscription> topicSubscriptions) {
		for (MqttTopicSubscription topicSubscription : topicSubscriptions) {
			String topicFilter = topicSubscription.topicName();
			// 以#或+符号开头的、以/符号结尾的订阅按非法订阅处理, 这里没有参考标准协议
			if (StrUtil.startWith(topicFilter, '+') || StrUtil.endWith(topicFilter, '/'))
				return false;
			if (StrUtil.contains(topicFilter, '#')) {
				// 如果出现多个#符号的订阅按非法订阅处理
				if (StrUtil.count(topicFilter, '#') > 1) return false;
			}
			if (StrUtil.contains(topicFilter, '+')) {
				//如果+符号和/+字符串出现的次数不等的情况按非法订阅处理
				if (StrUtil.count(topicFilter, '+') != StrUtil.count(topicFilter, "/+")) return false;
			}
		}
		return true;
	}

	private void sendRetainMessage(Channel channel, String clientId, String topicFilter, MqttQoS mqttQoS, boolean noLocal) {
		List<RetainMessageStore> retainMessageStores = retainMessageStoreService.search(topicFilter);
		retainMessageStores.forEach(retainMessageStore -> {
			if (noLocal && clientId.equals(retainMessageStore.getPublisher())) return;
			MqttQoS respQoS = retainMessageStore.getMqttQoS() > mqttQoS.value() ? mqttQoS : MqttQoS.valueOf(retainMessageStore.getMqttQoS());
			int messageId = 0;
			if (respQoS != MqttQoS.AT_MOST_ONCE) {
				messageId = messageIdService.getNextMessageId();
				DupPublishMessageStore message = new DupPublishMessageStore().setClientId(clientId)
					.setTopic(retainMessageStore.getTopic()).setMessageId(messageId)
					.setMqttQoS(respQoS.value()).setMessageBytes(retainMessageStore.getMessageBytes());
				message.setRetain(true);
				pending.put(clientId, message);
			}
			channel.writeAndFlush(new MqttPublishMessage(
				new MqttFixedHeader(MqttMessageType.PUBLISH, false, respQoS, true, 0),
				new MqttPublishVariableHeader(retainMessageStore.getTopic(), messageId),
				Unpooled.wrappedBuffer(retainMessageStore.getMessageBytes())));
		});
	}

}
