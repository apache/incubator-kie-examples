# WS-HumanTask lifecycle on Spring Boot

The [manager approval process](src/main/resources/manager_approval.bpmn) offers a task to
`john` and `dave`. With `kogito.usertasks.lifecycle=ws-human-task` in
[application.properties](src/main/resources/application.properties), a manager can stop work
and start again without releasing the task to another manager.

## Run the example

With Java 17 or later and Maven, run these commands in this directory.

```sh
mvn clean package
java -jar target/process-usertasks-ws-humantask-lifecycle-springboot.jar
```

The application keeps state in memory. Restarting it removes pending approvals.

## Stop and restart an approval

In another terminal with `curl` and `jq`, start a process and look up its task for John.

```sh
base=http://localhost:8080
processId=$(curl -fsS -H 'Content-Type: application/json' -d '{}' "$base/manager_approval" | jq -er '.id')
tasks=$(curl -fsS "$base/usertasks/instance?user=john&processInstanceId=$processId")
echo "$tasks" | jq '.[].status.name'
taskId=$(echo "$tasks" | jq -er '.[0].id')
```

The task starts in `Ready`. Run the following transitions and inspect the state and owner after each step.

```sh
for action in claim start stop start complete
do
  curl -fsS -H 'Content-Type: application/json' \
    -d "{\"transitionId\":\"$action\",\"data\":{}}" \
    "$base/usertasks/instance/$taskId/transition?user=john" | jq -r '[.status.name, .actualOwner] | @tsv'
done
```

The states are `Reserved`, `InProgress`, `Reserved`, `InProgress`, and `Completed`.
After `stop`, John still owns the task. He can start it again without a second claim.
Completing the task ends the process.
