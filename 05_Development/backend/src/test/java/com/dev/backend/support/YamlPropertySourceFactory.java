package com.dev.backend.support;

import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.PropertySourceFactory;

import java.util.Properties;

/** Cho phép @PropertySource nạp file YAML (application.yml / application-test.yml) khi không có Spring Boot. */
public class YamlPropertySourceFactory implements PropertySourceFactory {

    @Override
    public PropertySource<?> createPropertySource(String name, EncodedResource resource) {
        YamlPropertiesFactoryBean factory = new YamlPropertiesFactoryBean();
        factory.setResources(resource.getResource());
        Properties props = factory.getObject();
        String sourceName = name != null ? name : resource.getResource().getDescription();
        return new PropertiesPropertySource(sourceName, props == null ? new Properties() : props);
    }
}
