# Meteored para MOAI GAMER

Meteored incluye una API en su [oferta comercial](https://www.meteored.com/business). El [catálogo de productos](https://dashboard.meteored.com/catalog) y **Request a demo** en la página comercial son las vías para consultar acceso. Pedí documentación, credenciales de prueba, cobertura en Argentina, cuota, precios, atribución y condiciones de uso para una app de Android TV. Consultá específicamente por pronóstico actual y por hora mediante coordenadas.

## Conexión prevista

La app conserva la ubicación automática por IP y la selección manual de ciudad. La URL HTTPS del servidor de MOAI se fija en el recurso `moai_meteored_gateway`, sin parámetros ni fragmento. Dejá ese valor vacío hasta tener un servidor que consulte Meteored con la credencial guardada del lado del servidor. El cliente solo le envía `latitude` y `longitude`.

El servidor debe devolver el pronóstico normalizado que consume la tarjeta existente. Usá `timezone` con un identificador IANA, `current.time` en segundos Unix, `temperature_2m` en °C, `weather_code` WMO e `is_day` de 0 o 1. En `hourly`, devolvé los cuatro campos como arreglos alineados. La respuesta debe incluir un dato actual vigente y al menos una hora futura válida. La estructura corresponde al contrato interno de MOAI. El formato que entregue Meteored deberá mapearse en el servidor cuando se disponga de su documentación.

Si la URL está vacía, la respuesta no es válida, la cuota se agota o la conexión falla, la app consulta Open‑Meteo para la misma ciudad. Ajustes muestra de qué fuente vino el último dato.
