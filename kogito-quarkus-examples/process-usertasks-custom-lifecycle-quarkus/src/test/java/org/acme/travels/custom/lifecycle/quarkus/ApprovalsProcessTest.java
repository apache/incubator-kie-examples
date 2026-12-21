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
package org.acme.travels.custom.lifecycle.quarkus;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.acme.travels.Address;
import org.acme.travels.Traveller;
import org.acme.travels.usertasks.CustomUserTaskLifeCycle;
import org.junit.jupiter.api.Test;
import org.kie.kogito.Model;
import org.kie.kogito.auth.IdentityProvider;
import org.kie.kogito.auth.IdentityProviders;
import org.kie.kogito.auth.SecurityPolicy;
import org.kie.kogito.process.Process;
import org.kie.kogito.process.ProcessInstance;
import org.kie.kogito.process.WorkItem;
import org.kie.kogito.usertask.UserTaskInstance;
import org.kie.kogito.usertask.UserTasks;

import io.quarkus.test.junit.QuarkusTest;

import jakarta.inject.Inject;
import jakarta.inject.Named;

import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@QuarkusTest
public class ApprovalsProcessTest {

    @Named("approvals")
    @Inject
    Process<? extends Model> approvalsProcess;

    @Inject
    UserTasks userTasks;

    @Test
    public void testApprovalProcess() {

        assertNotNull(approvalsProcess);

        Model m = approvalsProcess.createModel();
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("traveller", new Traveller("John", "Doe", "john.doe@example.com", "American", new Address("main street", "Boston", "10005", "US")));
        m.fromMap(parameters);

        ProcessInstance<?> processInstance = approvalsProcess.createInstance(m);
        processInstance.start();
        assertEquals(org.kie.api.runtime.process.ProcessInstance.STATE_ACTIVE, processInstance.status());

        IdentityProvider identity = IdentityProviders.of("admin", Collections.singletonList("managers"));
        SecurityPolicy policy = SecurityPolicy.of(identity);

        processInstance.workItems(policy);

        List<WorkItem> workItems = processInstance.workItems(policy);
        assertEquals(1, workItems.size());
        Map<String, Object> results = new HashMap<>();
        results.put("approved", true);
        processInstance.completeWorkItem(workItems.get(0).getId(), results, policy);

        policy = SecurityPolicy.of(IdentityProviders.of("admin", singletonList("mgmt")));
        workItems = processInstance.workItems(policy);
        assertEquals(0, workItems.size());

        identity = IdentityProviders.of("john", Collections.singletonList("managers"));
        policy = SecurityPolicy.of(identity);

        processInstance.workItems(policy);

        workItems = processInstance.workItems(policy);
        assertEquals(1, workItems.size());

        results.put("approved", false);
        processInstance.completeWorkItem(workItems.get(0).getId(), results, policy);
        assertThat(approvalsProcess.instances().findById(processInstance.id())).isNotPresent();
    }

    @Test
    public void testApprovalProcessViaPhases() {

        assertNotNull(approvalsProcess);

        Model m = approvalsProcess.createModel();
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("traveller", new Traveller("John", "Doe", "john.doe@example.com", "American", new Address("main street", "Boston", "10005", "US")));
        m.fromMap(parameters);

        ProcessInstance<?> processInstance = approvalsProcess.createInstance(m);
        processInstance.start();
        assertEquals(org.kie.api.runtime.process.ProcessInstance.STATE_ACTIVE, processInstance.status());

        IdentityProvider manager = IdentityProviders.of("manager", singletonList("managers"));
        assertThat(processInstance.workItems(SecurityPolicy.of(manager))).hasSize(1);
        List<UserTaskInstance> firstTasks = userTasks.instances().findByIdentity(manager);
        assertThat(firstTasks).hasSize(1);
        UserTaskInstance first = firstTasks.get(0);
        assertThat(first.getStatus()).isEqualTo(CustomUserTaskLifeCycle.ACTIVE);

        // Starting a task with one potential user claims it automatically.
        first.transition(CustomUserTaskLifeCycle.START, Map.of(), manager);
        assertThat(first.getStatus()).isEqualTo(CustomUserTaskLifeCycle.RESERVED);
        assertThat(first.getActualOwner()).isEqualTo("manager");
        first.transition(CustomUserTaskLifeCycle.COMPLETE, Map.of("approved", true), manager);
        assertThat(first.getStatus()).isEqualTo(CustomUserTaskLifeCycle.COMPLETED);
        assertThat(first.getOutputs()).containsEntry("approved", true);

        SecurityPolicy policy = SecurityPolicy.of(IdentityProviders.of("admin", singletonList("mgmt")));
        assertThat(processInstance.workItems(policy)).isEmpty();

        IdentityProvider john = IdentityProviders.of("john", singletonList("managers"));
        assertThat(processInstance.workItems(SecurityPolicy.of(john))).hasSize(1);
        List<UserTaskInstance> secondTasks = userTasks.instances().findByIdentity(john);
        assertThat(secondTasks).hasSize(1);
        UserTaskInstance second = secondTasks.get(0);
        assertThat(second.getStatus()).isEqualTo(CustomUserTaskLifeCycle.ACTIVE);

        // The second task is assigned to the group and needs an explicit claim.
        second.transition(CustomUserTaskLifeCycle.START, Map.of(), john);
        assertThat(second.getStatus()).isEqualTo(CustomUserTaskLifeCycle.STARTED);
        assertThat(second.getActualOwner()).isNull();
        second.transition(CustomUserTaskLifeCycle.CLAIM, Map.of(), john);
        assertThat(second.getStatus()).isEqualTo(CustomUserTaskLifeCycle.RESERVED);
        assertThat(second.getActualOwner()).isEqualTo("john");
        second.transition(CustomUserTaskLifeCycle.COMPLETE, Map.of("approved", false), john);
        assertThat(second.getStatus()).isEqualTo(CustomUserTaskLifeCycle.COMPLETED);
        assertThat(second.getOutputs()).containsEntry("approved", false);

        assertThat(approvalsProcess.instances().findById(processInstance.id())).isNotPresent();
    }
}
