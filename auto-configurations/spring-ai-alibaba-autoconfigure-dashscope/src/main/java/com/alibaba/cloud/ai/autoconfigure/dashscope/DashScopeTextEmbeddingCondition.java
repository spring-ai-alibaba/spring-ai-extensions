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
package com.alibaba.cloud.ai.autoconfigure.dashscope;

import com.alibaba.cloud.ai.model.SpringAIAlibabaModels;

import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Selects DashScope text embeddings using the text-specific property when present, falling
 * back to the general embedding property for existing configurations.
 */
final class DashScopeTextEmbeddingCondition implements Condition {

	@Override
	public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
		Environment environment = context.getEnvironment();
		String provider = environment.getProperty(SpringAIModelProperties.TEXT_EMBEDDING_MODEL);
		if (provider == null) {
			provider = environment.getProperty(SpringAIModelProperties.EMBEDDING_MODEL);
		}
		return provider == null || SpringAIAlibabaModels.DASHSCOPE.equalsIgnoreCase(provider);
	}

}
