# integration-outbound-gateway

![Version: 0.1.0](https://img.shields.io/badge/Version-0.1.0-informational?style=flat-square) ![Type: application](https://img.shields.io/badge/Type-application-informational?style=flat-square) ![AppVersion: 0.1.0](https://img.shields.io/badge/AppVersion-0.1.0-informational?style=flat-square)

Camel routes to external systems (Registries/"MyData" and Services, existing, unchanged). A Registries/"MyData" route may target Data Factory instead -- a per-route authMode/target choice, NOT a third category. Also an internal in-process trigger interface.

**Homepage:** <https://github.com/epam/dsdp-integration-outbound-gateway>

## Maintainers

| Name | Email | Url |
| ---- | ------ | --- |
| DEV Team |  |  |

## Source Code

* <https://github.com/epam/dsdp-integration-outbound-gateway>

## Values

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| affinity | object | `{}` |  |
| automountServiceAccountToken | bool | `true` |  |
| certificate.issuerName | string | `""` |  |
| certificate.kafka.enabled | bool | `false` |  |
| certificate.mongodb.enabled | bool | `false` |  |
| clusterName | string | `""` |  |
| config.audit.kafka.schemaRegistryUrl | string | `""` |  |
| config.forwardedHeaders | list | `[]` |  |
| config.resilience | object | `{}` |  |
| config.server.max-http-request-header-size | string | `"32KB"` |  |
| container.extraEnvVars | string | `""` |  |
| container.extraVolumeMounts | string | `""` |  |
| container.extraVolumes | string | `""` |  |
| container.livenessProbe | string | `"httpGet:\n  path: /actuator/health/liveness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: X-B3-Sampled\n      value: \"0\"\nfailureThreshold: 1\ninitialDelaySeconds: 180\nperiodSeconds: 20\nsuccessThreshold: 1\ntimeoutSeconds: 5\n"` |  |
| container.port | int | `8080` |  |
| container.readinessProbe | string | `"httpGet:\n  path: /actuator/health/readiness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: X-B3-Sampled\n      value: \"0\"\nfailureThreshold: 30\ninitialDelaySeconds: 30\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 1\n"` |  |
| container.resources.limits | object | `{}` |  |
| container.resources.requests | object | `{}` |  |
| container.securityContext.runAsUser | int | `1001` |  |
| container.startupProbe | string | `""` |  |
| digitalBridge.credentials.secretName | string | `"digital-bridge-credentials"` |  |
| digitalBridge.url | string | `""` |  |
| dnsPolicy | string | `"ClusterFirst"` |  |
| dnsWildcard | string | `""` |  |
| extraInitContainers | string | `""` |  |
| extraTrafficExcludeOutboundPorts | string | `""` |  |
| fullnameOverride | string | `""` |  |
| global.deploymentMode | string | `nil` |  |
| global.deploymentStrategy | string | `"Recreate"` |  |
| global.imagePullSecrets | list | `[]` |  |
| image.digest | string | `""` |  |
| image.pullPolicy | string | `"IfNotPresent"` |  |
| image.pullSecrets[0] | string | `"regcred"` |  |
| image.repository | string | `"integration-outbound-gateway"` |  |
| image.tag | string | `"latest"` |  |
| ingress.enabled | bool | `true` |  |
| ingress.ingressClassName | string | `""` |  |
| ingress.istioGatewayPort | int | `443` |  |
| ingress.paths[0] | string | `"/api/outbound-gateway"` |  |
| istio.sidecar.enabled | bool | `true` |  |
| istio.sidecar.requestsLimitsEnabled | bool | `true` |  |
| istio.sidecar.resources.limits | object | `{}` |  |
| istio.sidecar.resources.requests | object | `{}` |  |
| kafka.bootstrapServers | string | `""` |  |
| kafka.schemaRegistrySecretName | string | `""` |  |
| kafka.secretName | string | `""` |  |
| kafka.ssl.enabled | bool | `true` |  |
| keycloak.certificatesEndpoint | string | `"/protocol/openid-connect/certs"` |  |
| keycloak.realms.admin | string | `"admin"` |  |
| keycloak.realms.mygov-biz | string | `"mygov-biz-portal"` |  |
| keycloak.url | string | `""` |  |
| lifecycleHooks | object | `{}` |  |
| logLevel | string | `"info"` |  |
| mongodb.appSecretKeys.password | string | `"digitalBridgeSvcPass"` |  |
| mongodb.appSecretKeys.username | string | `"digitalBridgeSvcName"` |  |
| mongodb.appSecretName | string | `"mongodb-app-secrets"` |  |
| mongodb.database | string | `"digital_bridge"` |  |
| mongodb.databaseOverride | string | `""` |  |
| mongodb.integrationSecretName | string | `"mongodb-connection-details"` |  |
| mongodb.ssl.mountPath | string | `"/opt/mongodb/ssl"` |  |
| nameOverride | string | `""` |  |
| networkPolicy.enabled | bool | `true` |  |
| networkPolicy.extraIngressFrom | list | `[]` |  |
| networkPolicy.ingressFrom[0].podSelector.matchLabels."app.kubernetes.io/name" | string | `"kong"` |  |
| networkPolicy.ingressFrom[1].podSelector.matchLabels."app.kubernetes.io/name" | string | `"bp-settings-service"` |  |
| networkPolicy.ingressFrom[2].podSelector.matchLabels."app.kubernetes.io/name" | string | `"integration-task-dispatcher"` |  |
| networkPolicy.localDevelopmentIngressFrom[0].podSelector.matchLabels.istio | string | `"ingressgateway"` |  |
| nodeSelector | object | `{}` |  |
| podAnnotations | object | `{}` |  |
| podSecurityContext.fsGroup | int | `1001` |  |
| replicas | int | `1` |  |
| s3.bucketName | string | `"camel-configs"` |  |
| s3.bucketNameOverride | string | `""` |  |
| s3.certificateAuthority.private | bool | `false` |  |
| s3.certificateAuthority.secret.key | string | `"cacert"` |  |
| s3.certificateAuthority.secret.mountPath | string | `"/etc/x509/s3"` |  |
| s3.certificateAuthority.secret.name | string | `""` |  |
| s3.url | string | `""` |  |
| schedulerName | string | `"default-scheduler"` |  |
| service.nodePort | string | `""` |  |
| service.port | int | `8080` |  |
| service.type | string | `"ClusterIP"` |  |
| serviceAccount.create | bool | `true` |  |
| serviceAccount.name | string | `"integration-outbound-gateway"` |  |
| serviceMonitor.enabled | bool | `false` |  |
| serviceMonitor.interval | string | `"15s"` |  |
| serviceMonitor.scrapePath | string | `"/actuator/prometheus"` |  |
| terminationGracePeriodSeconds | int | `30` |  |
| tolerations | list | `[]` |  |
