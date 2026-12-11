"""Eureka registration for the notification microservice."""
import os

import py_eureka_client.eureka_client as eureka_client

PORT = int(os.getenv("PORT", "8084"))
HOST = os.getenv("HOST", "localhost")
EUREKA_SERVER = os.getenv("EUREKA_SERVER", "http://localhost:8761/eureka/")


async def register() -> None:
    await eureka_client.init_async(
        eureka_server=EUREKA_SERVER,
        app_name="NOTIFICATION-SERVICE",
        instance_host=HOST,
        instance_port=PORT,
        instance_id=f"notification-service:{PORT}",
        health_check_url=f"http://{HOST}:{PORT}/health",
        status_page_url=f"http://{HOST}:{PORT}/health",
    )


async def deregister() -> None:
    await eureka_client.stop_async()