# Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
# SPDX-License-Identifier: AGPL-3.0-only
# This file is part of Kumbuka and is licensed under the GNU Affero
# General Public License v3.0 only. See the LICENSE file in the
# repository root for the full licence text.

# The image of the fixture service, built by the probes from target/quarkus-app
# (the context the profiles name under settings.Image). The runtime stage of
# the contract (C24.1), without the build stage: Maven has built the
# application already.
FROM eclipse-temurin:21-jre-alpine
ENV LANG=en_US.UTF-8
WORKDIR /deployments
COPY --chown=1000 lib/ /deployments/lib/
COPY --chown=1000 app/ /deployments/app/
COPY --chown=1000 quarkus/ /deployments/quarkus/
COPY --chown=1000 quarkus-run.jar /deployments/quarkus-run.jar
USER 1000
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/deployments/quarkus-run.jar"]
