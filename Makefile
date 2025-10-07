.PHONY: build verify test it image tidy run
build:     ## Compile all modules
\t./mvnw -q -B -DskipTests package
verify:    ## Lint + tests + coverage + static analysis
\t./mvnw -q -B verify
test:      ## Unit tests only
\t./mvnw -q -B -DskipITs test
it:        ## Integration tests (Testcontainers)
\t./mvnw -q -B -DskipITs=false -Pit-tests verify
image:     ## Build OCI image (no Docker daemon needed)
\t./mvnw -q -B -DskipTests jib:dockerBuild
tidy:      ## Reformat sources
\t./mvnw -q -B spotless:apply
run:       ## Run admin API locally
\tjava -jar modules/admin-api/target/admin-api-*.jar
