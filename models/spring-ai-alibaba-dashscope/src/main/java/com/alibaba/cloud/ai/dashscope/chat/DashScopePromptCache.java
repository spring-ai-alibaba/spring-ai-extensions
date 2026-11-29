/*
 * Copyright 2024-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.alibaba.cloud.ai.dashscope.chat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.alibaba.cloud.ai.dashscope.common.DashScopeApiConstants;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.util.StringUtils;

/** Resolves native DashScope cache breakpoints without changing the input messages. */
public final class DashScopePromptCache {

	private static final int MAX_BREAKPOINTS = 4;

	private static final Map<String, String> EPHEMERAL = Map.of("type", "ephemeral");

	private DashScopePromptCache() {
	}

	public static Map<Integer, Map<String, String>> breakpoints(List<Message> messages,
			@Nullable DashScopeCacheStrategy strategy) {
		Map<Integer, Map<String, String>> breakpoints = new HashMap<>();
		for (int i = 0; i < messages.size(); i++) {
			Map<String, String> control = explicitControl(messages.get(i));
			if (!control.isEmpty()) {
				breakpoints.put(i, control);
			}
		}
		if (strategy == null || strategy == DashScopeCacheStrategy.NONE) {
			return breakpoints;
		}

		int systemBreakpoint = -1;
		for (int i = 0; i < messages.size() && messages.get(i).getMessageType() == MessageType.SYSTEM; i++) {
			if (StringUtils.hasText(messages.get(i).getText())) {
				systemBreakpoint = i;
			}
		}
		if (systemBreakpoint >= 0 && breakpoints.size() < MAX_BREAKPOINTS) {
			breakpoints.putIfAbsent(systemBreakpoint, EPHEMERAL);
		}
		if (strategy == DashScopeCacheStrategy.CONVERSATION_HISTORY && breakpoints.size() < MAX_BREAKPOINTS) {
			for (int i = messages.size() - 2; i > systemBreakpoint; i--) {
				Message candidate = messages.get(i);
				if (candidate.getMessageType() != MessageType.SYSTEM && hasContent(candidate)) {
					breakpoints.putIfAbsent(i, EPHEMERAL);
					break;
				}
			}
		}
		return breakpoints;
	}

	private static boolean hasContent(Message message) {
		if (message instanceof ToolResponseMessage toolResponse) {
			return !toolResponse.getResults().isEmpty();
		}
		return StringUtils.hasText(message.getText());
	}

	private static Map<String, String> explicitControl(Message message) {
		var metadata = message.getMetadata();
		if (metadata == null || !(metadata.get(DashScopeApiConstants.CACHE_CONTROL) instanceof Map<?, ?> values)) {
			return Map.of();
		}
		Map<String, String> control = new HashMap<>();
		values.forEach((key, value) -> {
			if (key instanceof String name && value instanceof String text) {
				control.put(name, text);
			}
		});
		return control;
	}

}
