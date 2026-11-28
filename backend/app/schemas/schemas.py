from pydantic import BaseModel, Field, ConfigDict
from typing import Optional, List
from datetime import datetime
from app.models.entities import UploadStatus, AccountStatus

# --- User Schemas ---
class UserCreate(BaseModel):
    email: str = Field(pattern=r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
    password: str = Field(min_length=8)

class UserLogin(BaseModel):
    email: str = Field(pattern=r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
    password: str

class UserResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    email: str
    account_status: AccountStatus
    created_at: datetime

class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserResponse

# --- Device Schemas ---
class DeviceRegister(BaseModel):
    device_name: str
    android_version: str
    app_version: str

class DeviceResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    user_id: str
    device_name: str
    android_version: str
    app_version: str
    last_seen: datetime

# --- Recording Schemas (Zero-Knowledge) ---
class RecordingCreate(BaseModel):
    device_id: Optional[str] = None
    encrypted_caller_reference: str
    recording_date: datetime
    duration_seconds: int
    encrypted_object_key: str
    encryption_version: str = "aes-256-gcm-v1"
    file_size: int

class RecordingUpdateStatus(BaseModel):
    upload_status: UploadStatus
    error_code: Optional[str] = None

class RecordingResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    user_id: str
    device_id: Optional[str]
    encrypted_caller_reference: str
    recording_date: datetime
    duration_seconds: int
    encrypted_object_key: str
    encryption_version: str
    file_size: int
    upload_status: UploadStatus
    created_at: datetime

class PresignedUrlRequest(BaseModel):
    recording_id: str

class PresignedUrlResponse(BaseModel):
    upload_url: Optional[str] = None
    download_url: Optional[str] = None
    expires_in_seconds: int
