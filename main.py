
from fastapi import FastAPI
from datetime import datetime, timezone
import os
import socket

app = FastAPI(title="Radvin VPN Server")

@app.get("/")
async def home():
    return {
        "name": "Radvin VPN",
        "status": "online",
        "message": "Server is running"
    }

@app.get("/connect")
async def connect():
    return {
        "status": "connected",
        "server": socket.gethostname(),
        "time": datetime.now(timezone.utc).isoformat()
    }

@app.get("/disconnect")
async def disconnect():
    return {
        "status": "disconnected"
    }

@app.get("/health")
async def health():
    return {"status": "healthy"}

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(
        app,
        host="0.0.0.0",
        port=int(os.environ.get("PORT", 8000))
    )
