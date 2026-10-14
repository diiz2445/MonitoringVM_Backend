package com.monitoring.metric.collector;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import org.springframework.stereotype.Component;

@Component
public class JsonPathExtractor {

    public Double extract(String json, String path) {
        try {
            Object result = JsonPath.read(json, path);
            if (result instanceof Number n) {
                return n.doubleValue();
            }
            if (result instanceof String s) {
                return Double.parseDouble(s);
            }
            throw new IllegalArgumentException("Value at path is not numeric: " + result);
        } catch (PathNotFoundException e) {
            throw new IllegalArgumentException("JsonPath not found: " + path);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to extract value: " + e.getMessage());
        }
    }
}
