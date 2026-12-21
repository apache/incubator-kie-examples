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
package org.acme.shipping;

import org.kie.api.KieServices;
import org.kie.api.runtime.KieSession;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ShippingApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(ShippingApplication.class, args);
    }

    @Override
    public void run(String... args) {
        KieSession session = KieServices.Factory.get().getKieClasspathContainer().newKieSession();
        try {
            session.insert(args.length == 0 ? 75 : Integer.parseInt(args[0]));
            session.fireAllRules();
        } finally {
            session.dispose();
        }
    }
}
