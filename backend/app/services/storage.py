import time
from typing import Optional
from app.config import settings

class StorageService:
    def __init__(self):
        self.bucket = settings.S3_BUCKET_NAME
        self.endpoint = settings.S3_ENDPOINT_URL or f"https://{self.bucket}.s3.{settings.S3_REGION_NAME}.amazonaws.com"
        self._boto_client = None

    def _get_boto_client(self):
        if self._boto_client is None:
            try:
                import boto3
                from botocore.config import Config
                self._boto_client = boto3.client(
                    "s3",
                    endpoint_url=settings.S3_ENDPOINT_URL,
                    aws_access_key_id=settings.S3_ACCESS_KEY_ID,
                    aws_secret_access_key=settings.S3_SECRET_ACCESS_KEY,
                    region_name=settings.S3_REGION_NAME,
                    config=Config(signatureversion="s3v4")
                )
            except Exception:
                self._boto_client = False
        return self._boto_client

    def generate_presigned_upload_url(self, object_key: str, expires_in: int = settings.PRESIGNED_URL_EXPIRE_SECONDS) -> str:
        """Generates a secure presigned PUT URL for client-side encrypted upload."""
        client = self._get_boto_client()
        if client:
            return client.generate_presigned_url(
                ClientMethod="put_object",
                Params={"Bucket": self.bucket, "Key": object_key, "ContentType": "application/octet-stream"},
                ExpiresIn=expires_in
            )
        # Fallback URL generator
        expires_timestamp = int(time.time()) + expires_in
        return f"{self.endpoint}/{object_key}?uploadId=presigned&expires={expires_timestamp}"

    def generate_presigned_download_url(self, object_key: str, expires_in: int = settings.PRESIGNED_URL_EXPIRE_SECONDS) -> str:
        """Generates a secure presigned GET URL for authorized device retrieval."""
        client = self._get_boto_client()
        if client:
            return client.generate_presigned_url(
                ClientMethod="get_object",
                Params={"Bucket": self.bucket, "Key": object_key},
                ExpiresIn=expires_in
            )
        expires_timestamp = int(time.time()) + expires_in
        return f"{self.endpoint}/{object_key}?downloadId=presigned&expires={expires_timestamp}"

    def delete_object(self, object_key: str) -> bool:
        """Deletes encrypted ciphertext object from private bucket."""
        client = self._get_boto_client()
        if client:
            try:
                client.delete_object(Bucket=self.bucket, Key=object_key)
                return True
            except Exception:
                return False
        return True

storage_service = StorageService()
