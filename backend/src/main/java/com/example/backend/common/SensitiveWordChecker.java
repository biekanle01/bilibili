package com.example.backend.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * 敏感词校验：启动时加载 classpath:sensitive-words.txt，只读缓存，做忽略大小写的包含匹配。
 */
@Component
public class SensitiveWordChecker {

    private static final Logger log = LoggerFactory.getLogger(SensitiveWordChecker.class);

    private static final String DEFAULT_RESOURCE = "sensitive-words.txt";

    private final List<String> words;

    public SensitiveWordChecker() {
        this.words = loadWords(DEFAULT_RESOURCE);
    }

    public boolean contains(String text) {
        if (text == null || text.isEmpty() || words.isEmpty()) {
            return false;
        }
        String candidate = stripWhitespace(text.toLowerCase(Locale.ROOT));
        if (candidate.isEmpty()) {
            return false;
        }
        for (String word : words) {
            if (candidate.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> loadWords(String resource) {
        ClassPathResource classPathResource = new ClassPathResource(resource);
        if (!classPathResource.exists()) {
            log.warn("敏感词库不存在，跳过敏感词校验：{}", resource);
            return List.of();
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(classPathResource.getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(line -> stripWhitespace(line.toLowerCase(Locale.ROOT)))
                    .filter(word -> !word.isEmpty())
                    .distinct()
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("加载敏感词库失败：" + resource, exception);
        }
    }

    private static String stripWhitespace(String text) {
        StringBuilder builder = new StringBuilder(text.length());
        text.codePoints()
                .filter(codePoint -> !Character.isWhitespace(codePoint) && !Character.isSpaceChar(codePoint))
                .forEach(builder::appendCodePoint);
        return builder.toString();
    }
}
