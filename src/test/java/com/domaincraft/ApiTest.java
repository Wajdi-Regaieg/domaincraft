package com.domaincraft;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:test")
@AutoConfigureMockMvc
class ApiTest {
    @Autowired MockMvc mvc;

    @Test
    void createModelValidateAndGenerate() throws Exception {
        String body = mvc.perform(post("/api/models").contentType("application/json")
                        .content("{\"name\":\"Library\",\"basePackage\":\"com.example.library\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String url = "/api/models/" + JsonPath.read(body, "$.id");
        mvc.perform(post(url + "/generate")).andExpect(status().isConflict());
        mvc.perform(post(url + "/aggregates").contentType("application/json")
                        .content("{\"name\":\"Book\",\"identity\":{\"name\":\"id\",\"type\":\"UUID\"},"
                                + "\"fields\":[{\"name\":\"title\",\"type\":\"STRING\"}]}"))
                .andExpect(status().isOk());
        mvc.perform(post(url + "/validate")).andExpect(status().isOk());
        mvc.perform(post(url + "/generate")).andExpect(status().isOk()).andExpect(jsonPath("$[0].path").exists());
    }
}
