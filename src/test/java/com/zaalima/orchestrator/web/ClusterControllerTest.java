package com.zaalima.orchestrator.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import org.junit.jupiter.api.Test;

class ClusterControllerTest {
    @Test void buildsTaskUriWithOrWithoutTrailingSlash() {
        assertEquals(URI.create("http://localhost:8081/api/tasks/execute?millis=250"),
                ClusterController.taskUri("http://localhost:8081", 250));
        assertEquals(URI.create("http://localhost:8081/api/tasks/execute?millis=250"),
                ClusterController.taskUri("http://localhost:8081/", 250));
    }

    @Test void preservesNodeBasePathWhenBuildingTaskUri() {
        assertEquals(URI.create("http://localhost:8081/worker/api/tasks/execute?millis=500"),
                ClusterController.taskUri("http://localhost:8081/worker", 500));
    }
}
