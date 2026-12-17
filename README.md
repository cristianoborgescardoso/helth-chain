# Health Chain Sandbox

An offline, fictional appointment-booking and deterministic payment-verification prototype. It demonstrates product and systems design only; it does not hold keys, access a blockchain, process real payments, or store health data.

## Run locally (Java 21 + Spring Boot)

```powershell
$env:JAVA_HOME='D:\windows_apps\jdk-21.0.7'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn test
mvn spring-boot:run
```

Visit `http://localhost:8080`. Enter a fictitious alias, reserve a slot, then use **Simulate valid payment and confirm**.

The implementation plan and RCS verification criteria are in [RCS_IMPLEMENTATION_PLAN.md](RCS_IMPLEMENTATION_PLAN.md).
