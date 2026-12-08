package com.hotel.inbox.autoconfigure;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.function.Consumer;

import com.hotel.inbox.InboxConsumer;
import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.aspect.InboxConsumerAspect;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ReflectionUtils;

public class InboxConsumerBeanPostProcessor implements BeanPostProcessor {

  private final ConfigurableListableBeanFactory beanFactory;

  public InboxConsumerBeanPostProcessor(final ConfigurableListableBeanFactory beanFactory) {
    this.beanFactory = beanFactory;
  }

  @Override
  public Object postProcessAfterInitialization(final Object bean, final String beanName) {
    if (!(bean instanceof Consumer<?>)) {
      return bean;
    }

    final InboxConsumer inboxConsumer = this.inboxConsumerFor(beanName);
    if (inboxConsumer == null) {
      return bean;
    }

    final String processorBeanName = switch (inboxConsumer.backend()) {
      case POSTGRESQL -> "postgresqlInboxProcessor";
      case MONGODB -> "mongoInboxProcessor";
    };
    final InboxProcessor inboxProcessor = this.beanFactory.getBean(processorBeanName, InboxProcessor.class);
    final AspectJProxyFactory proxyFactory = new AspectJProxyFactory(bean);
    proxyFactory.addAspect(new InboxConsumerAspect(inboxProcessor, inboxConsumer.consumerId()));
    return proxyFactory.getProxy(this.beanFactory.getBeanClassLoader());
  }

  private InboxConsumer inboxConsumerFor(final String beanName) {
    if (!this.beanFactory.containsBeanDefinition(beanName)) {
      return null;
    }
    final BeanDefinition beanDefinition = this.beanFactory.getBeanDefinition(beanName);
    final String factoryBeanName = beanDefinition.getFactoryBeanName();
    final String factoryMethodName = beanDefinition.getFactoryMethodName();
    if (factoryBeanName == null || factoryMethodName == null) {
      return null;
    }
    final Class<?> factoryBeanType = this.beanFactory.getType(factoryBeanName);
    if (factoryBeanType == null) {
      throw new IllegalStateException("Cannot resolve consumer bean factory type: " + factoryBeanName);
    }
    final Method resolvedFactoryMethod = beanDefinition instanceof RootBeanDefinition rootBeanDefinition
        ? rootBeanDefinition.getResolvedFactoryMethod()
        : null;
    final Method factoryMethod = resolvedFactoryMethod != null
        ? resolvedFactoryMethod
        : Arrays.stream(ReflectionUtils.getAllDeclaredMethods(factoryBeanType))
            .filter(method -> method.getName().equals(factoryMethodName))
            .filter(method -> AnnotatedElementUtils.hasAnnotation(method, InboxConsumer.class))
            .findFirst()
            .orElse(null);
    if (factoryMethod == null) {
      return null;
    }
    return AnnotatedElementUtils.findMergedAnnotation(factoryMethod, InboxConsumer.class);
  }
}
