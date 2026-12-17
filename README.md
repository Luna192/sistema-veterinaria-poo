# Sistema de Gestión Veterinaria

Trabajo Integrador Final — Programación Orientada a Objetos I.

Aplicación de escritorio para administrar clientes, mascotas, turnos, servicios, historial médico y vacunaciones de una veterinaria.

## Funcionalidades

- Alta de clientes y mascotas, actualización de contactos, edición y baja lógica de mascotas.
- Registro de turnos con múltiples servicios, control de solapamientos y estados.
- Consultas médicas, peluquería, vacunación y guardería con capacidad de 10 mascotas simultáneas.
- Historial de atenciones, aplicaciones de vacunas con o sin turno y alertas de vencimiento.
- Cálculo de importes con conservación de precios históricos; no incluye gestión de pagos.
- Persistencia mediante JPA/Hibernate y H2.

## Arquitectura

| Paquete | Responsabilidad |
|---|---|
| `modelo` | Entidades, reglas propias del dominio, enumeraciones e interfaz Facturable. |
| `aplicacion` | Coordinación de casos de uso, registros, servicios y transacciones. |
| `persistencia` | Repositorios y acceso a datos mediante JPA. |
| `interfaz` | Presentación JavaFX y controladores. |
| `src/test/java` | Pruebas de dominio, aplicación, persistencia e interfaz. |

La interfaz sigue una organización basada en MVC, con separación adicional de aplicación y persistencia. El dominio utiliza encapsulamiento, composición, herencia y polimorfismo. `Servicio` es abstracta y `Facturable` define el contrato de cálculo de importes.

## Tecnologías

Java 17, JavaFX 21, Maven Wrapper, Jakarta Persistence 3.1, Hibernate 6.6, H2 2.3 y JUnit 5.

## Ejecución

Requisitos: JDK 17 o superior, entorno gráfico y conexión a Internet para descargar las dependencias en la primera ejecución.

```powershell
 git clone https://github.com/Luna192/sistema-veterinaria-poo.git
 cd sistema-veterinaria-poo
 .\mvnw.cmd clean javafx:run
```

En Linux/macOS:

```sh
sh ./mvnw clean javafx:run
```

## Pruebas

Windows:

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd -Ppruebas-interfaz test
```

Linux/macOS:

```sh
sh ./mvnw clean verify
sh ./mvnw -Ppruebas-interfaz test
```

El perfil `pruebas-interfaz` habilita las pruebas de JavaFX y requiere un entorno gráfico adecuado.

## Documentación

- [Reglas de negocio](docs/reglas-negocio.md)

## Estado

Documentación basada en la implementación de la rama `integracion-final`, revisada el 17 de diciembre de 2026.
