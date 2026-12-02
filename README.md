# Sistema de Gestion Terapeutica Infantil

Aplicacion web Java 17 con Maven, Jakarta Servlet/JSP, Apache Tomcat 10.1, Azure SQL y despliegue en Render mediante Docker.

## Requisitos
- JDK 17
- Maven 3.9+
- Apache Tomcat 10.1+ para ejecucion local
- Una base de datos Azure SQL accesible desde el entorno donde se ejecuta la aplicacion

## Configurar Azure SQL
1. Crea o selecciona tu base de datos en Azure SQL.
2. Configura el firewall para permitir conexiones desde el entorno que utilizara la aplicacion. En produccion, limita el acceso a las IP necesarias; no habilites acceso universal salvo que sea estrictamente necesario.
3. Ejecuta `database/schema_azure_sql.sql` en la base de datos correspondiente.
4. Crea un usuario SQL con los permisos minimos necesarios para la aplicacion.

## Variables de entorno obligatorias
La aplicacion no contiene credenciales predeterminadas. Debes definir:

- `DB_URL`: cadena JDBC sin usuario ni contraseña.
- `DB_USER`: usuario SQL de Azure.
- `DB_PASSWORD`: contraseña de ese usuario.

Ejemplo de `DB_URL` para la base `TerapiaInfantil`:

```text
jdbc:sqlserver://terapia-infantil.database.windows.net:1433;databaseName=TerapiaInfantil;encrypt=true;trustServerCertificate=false;hostNameInCertificate=*.database.windows.net;loginTimeout=30;
```

Para desarrollo local, copia `.env.example` como `.env` y completa los valores. La aplicacion Java lee variables del entorno del proceso; un archivo `.env` por si solo no es cargado automaticamente por Java/Tomcat. Configura esas variables en el entorno de ejecucion local.

**Nunca subas `.env` ni credenciales reales a GitHub.** El archivo `.env.example` contiene solo marcadores de posicion.

## Ejecutar y compilar

```bash
mvn clean package
```

El archivo WAR se genera en `target/SistemaTerapiaInfantil.war`.

## Desplegar en Render
1. Conecta el repositorio de GitHub como un Web Service.
2. Selecciona el entorno Docker y la rama `main`.
3. Deja Root Directory vacio si `Dockerfile` esta en la raiz.
4. En Environment agrega `DB_URL`, `DB_USER` y `DB_PASSWORD` con los valores reales desde el panel de Render.
5. Despliega y revisa los logs.

No agregues las credenciales a `render.yaml`, al codigo fuente ni al repositorio.
