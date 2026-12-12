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

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.embedding.text.DashScopeEmbeddingModel;
import org.junit.jupiter.api.Test;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.retry.autoconfigure.SpringAiRetryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class DashScopeOpenAiEmbeddingAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ToolCallingAutoConfiguration.class,
				SpringAiRetryAutoConfiguration.class, DashScopeChatAutoConfiguration.class,
				DashScopeEmbeddingAutoConfiguration.class, OpenAiEmbeddingAutoConfiguration.class))
		.withUserConfiguration(EmbeddingConsumerConfiguration.class)
		.withPropertyValues("spring.ai.model.chat=dashscope", "spring.ai.model.embedding=openai",
				"spring.ai.dashscope.api-key=test-key", "spring.ai.openai.api-key=test-key");

	@Test
	void dashScopeChatAndOpenAiEmbeddingHaveNoInjectionConflict() {
		this.contextRunner.run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context).hasSingleBean(DashScopeChatModel.class);
			assertThat(context).hasSingleBean(OpenAiEmbeddingModel.class);
			assertThat(context).doesNotHaveBean(DashScopeEmbeddingModel.class);
			assertThat(context).hasSingleBean(EmbeddingModel.class);
			assertThat(context.getBean(EmbeddingConsumer.class).embeddingModel())
				.isSameAs(context.getBean(OpenAiEmbeddingModel.class));
		});
	}

	@Configuration(proxyBeanMethods = false)
	static class EmbeddingConsumerConfiguration {

		@Bean
		EmbeddingConsumer embeddingConsumer(EmbeddingModel embeddingModel) {
			return new EmbeddingConsumer(embeddingModel);
		}

	}

	record EmbeddingConsumer(EmbeddingModel embeddingModel) {
	}

}
