/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.example;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ManagerApprovalTest {

    @Test
    void stopAndRestartApproval(@Autowired WebApplicationContext context) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String process = mvc.perform(post("/manager_approval").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String processId = JsonPath.read(process, "$.id");

        String tasks = mvc.perform(get("/usertasks/instance").param("user", "john").param("processInstanceId", processId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status.name").value("Ready"))
                .andExpect(jsonPath("$[0].processInfo.processInstanceId").value(processId))
                .andReturn().getResponse().getContentAsString();
        String taskId = JsonPath.read(tasks, "$[0].id");

        transition(mvc, taskId, "claim", "Reserved");
        transition(mvc, taskId, "start", "InProgress");
        transition(mvc, taskId, "stop", "Reserved");
        transition(mvc, taskId, "start", "InProgress");
        transition(mvc, taskId, "complete", "Completed");

        mvc.perform(get("/manager_approval/{id}", processId)).andExpect(status().isNotFound());
    }

    private void transition(MockMvc mvc, String taskId, String action, String expectedStatus) throws Exception {
        mvc.perform(post("/usertasks/instance/{taskId}/transition", taskId)
                .param("user", "john")
                .contentType(APPLICATION_JSON)
                .content("""
                        {"transitionId":"%s","data":{}}
                        """.formatted(action)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.actualOwner").value("john"))
                .andExpect(jsonPath("$.status.name").value(expectedStatus));
    }
}
