/**
 * Copyright (c) 2018, Mr.Wang (recallcode@aliyun.com) All rights reserved.
 */

package cn.wizzer.iot.mqtt.server.common.subscribe;

import java.io.Serializable;

/**
 * 订阅存储
 */
public class SubscribeStore implements Serializable {

    private boolean noLocal;
    private boolean retainAsPublished;
	private static final long serialVersionUID = 1276156087085594264L;

	private String clientId;

	private String topicFilter;

	private int mqttQoS;

	public SubscribeStore(String clientId, String topicFilter, int mqttQoS) {
		this.clientId = clientId;
		this.topicFilter = topicFilter;
		this.mqttQoS = mqttQoS;
	}

	public String getClientId() {
		return clientId;
	}

	public SubscribeStore setClientId(String clientId) {
		this.clientId = clientId;
		return this;
	}

	public String getTopicFilter() {
		return topicFilter;
	}

	public SubscribeStore setTopicFilter(String topicFilter) {
		this.topicFilter = topicFilter;
		return this;
	}

	public int getMqttQoS() {
		return mqttQoS;
	}

	public SubscribeStore setMqttQoS(int mqttQoS) {
		this.mqttQoS = mqttQoS;
		return this;
	}
    public boolean isNoLocal() { return noLocal; }

    public void setNoLocal(boolean noLocal) { this.noLocal = noLocal; }

    public boolean isRetainAsPublished() { return retainAsPublished; }

    public void setRetainAsPublished(boolean retainAsPublished) { this.retainAsPublished = retainAsPublished; }

}
