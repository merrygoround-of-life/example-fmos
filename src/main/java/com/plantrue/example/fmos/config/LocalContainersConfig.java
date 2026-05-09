package com.plantrue.example.fmos.config;

import com.redis.testcontainers.RedisContainer;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.util.List;

@Configuration(proxyBeanMethods = false)
@Profile("local")
public class LocalContainersConfig {

	@Bean
	@ServiceConnection
	PostgreSQLContainer<?> postgresContainer(DataSourceProperties props) {
		PostgreSQLContainer<?> c = new PostgreSQLContainer<>(DockerImageName.parse("postgres:17-alpine"));
		c.setPortBindings(List.of(jdbcPort(props.getUrl()) + ":5432"));
		return c;
	}

	@Bean
	@ServiceConnection
	KafkaContainer kafkaContainer(KafkaProperties props) {
		KafkaContainer c = new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.0"));
		c.setPortBindings(List.of(hostPort(props.getBootstrapServers().getFirst()) + ":9092"));
		return c;
	}

	@Bean
	@ServiceConnection
	RedisContainer redisContainer(RedisProperties props) {
		RedisContainer c = new RedisContainer(DockerImageName.parse("redis:7-alpine"));
		c.setPortBindings(List.of(props.getPort() + ":6379"));
		return c;
	}

	@Bean
	GenericContainer<?> mosquittoContainer(MqttProperties props) {
		GenericContainer<?> c = new GenericContainer<>(DockerImageName.parse("eclipse-mosquitto:2"))
				.withCommand("mosquitto -c /mosquitto-no-auth.conf");
		c.setPortBindings(List.of(props.port() + ":1883"));
		return c;
	}

	private static int jdbcPort(String jdbcUrl) {
		return URI.create(jdbcUrl.substring("jdbc:".length())).getPort();
	}

	private static int hostPort(String hostColonPort) {
		return Integer.parseInt(hostColonPort.substring(hostColonPort.lastIndexOf(':') + 1));
	}
}
