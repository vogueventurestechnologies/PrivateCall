import os
from typing import Optional

class Settings:
    PROJECT_NAME: str = os.getenv("PROJECT_NAME", "PrivateCall Backend")
    API_V1_STR: str = os.getenv("API_V1_STR", "/api/v1")
    SECRET_KEY: str = os.getenv("SECRET_KEY", "INSECURE_DEV_SECRET_CHANGE_IN_PRODUCTION_KEY_32CHARS")
    ACCESS_TOKEN_EXPIRE_MINUTES: int = int(os.getenv("ACCESS_TOKEN_EXPIRE_MINUTES", str(60 * 24 * 7)))
    ALGORITHM: str = "HS256"

    # Database: Default to local SQLite for development/testing if not specified
    DATABASE_URL: str = os.getenv("DATABASE_URL", "sqlite:///./privatecall.db")

    # S3 Compatible Private Storage (Zero-Knowledge)
    S3_ENDPOINT_URL: Optional[str] = os.getenv("S3_ENDPOINT_URL", None)
    S3_ACCESS_KEY_ID: str = os.getenv("S3_ACCESS_KEY_ID", "minioadmin")
    S3_SECRET_ACCESS_KEY: str = os.getenv("S3_SECRET_ACCESS_KEY", "minioadmin")
    S3_BUCKET_NAME: str = os.getenv("S3_BUCKET_NAME", "privatecall-recordings")
    S3_REGION_NAME: str = os.getenv("S3_REGION_NAME", "us-east-1")
    PRESIGNED_URL_EXPIRE_SECONDS: int = int(os.getenv("PRESIGNED_URL_EXPIRE_SECONDS", "900"))

settings = Settings()
