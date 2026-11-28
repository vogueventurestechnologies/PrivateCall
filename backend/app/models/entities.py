import uuid
from datetime import datetime
from sqlalchemy import Column, String, DateTime, Enum, ForeignKey, Integer, BigInteger
from sqlalchemy.orm import relationship
import enum
from app.database.connection import Base

class AccountStatus(str, enum.Enum):
    ACTIVE = "active"
    SUSPENDED = "suspended"
    PENDING_DELETION = "pending_deletion"

class UploadStatus(str, enum.Enum):
    PENDING = "pending"
    UPLOADING = "uploading"
    COMPLETED = "completed"
    FAILED = "failed"

class User(Base):
    __tablename__ = "users"

    id = Column(String(36), primary_key=True, default=lambda: str(uuid.uuid4()), index=True)
    email = Column(String(255), unique=True, nullable=False, index=True)
    password_hash = Column(String(255), nullable=False)
    account_status = Column(Enum(AccountStatus), default=AccountStatus.ACTIVE, nullable=False)
    created_at = Column(DateTime, default=datetime.utcnow, nullable=False)

    devices = relationship("Device", back_populates="user", cascade="all, delete-orphan")
    recordings = relationship("Recording", back_populates="user", cascade="all, delete-orphan")

class Device(Base):
    __tablename__ = "devices"

    id = Column(String(36), primary_key=True, default=lambda: str(uuid.uuid4()), index=True)
    user_id = Column(String(36), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    device_name = Column(String(100), nullable=False)
    android_version = Column(String(50), nullable=False)
    app_version = Column(String(50), nullable=False)
    last_seen = Column(DateTime, default=datetime.utcnow, nullable=False)

    user = relationship("User", back_populates="devices")
    recordings = relationship("Recording", back_populates="device")

class Recording(Base):
    __tablename__ = "recordings"

    id = Column(String(36), primary_key=True, default=lambda: str(uuid.uuid4()), index=True)
    user_id = Column(String(36), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    device_id = Column(String(36), ForeignKey("devices.id", ondelete="SET NULL"), nullable=True, index=True)
    
    # Zero-knowledge: Phone number / caller ID is client-side encrypted reference or salted hash
    encrypted_caller_reference = Column(String(255), nullable=False)
    recording_date = Column(DateTime, nullable=False, index=True)
    duration_seconds = Column(Integer, nullable=False, default=0)
    
    # Storage reference: S3 object key for the AES-256-GCM ciphertext
    encrypted_object_key = Column(String(512), unique=True, nullable=False)
    encryption_version = Column(String(20), default="aes-256-gcm-v1", nullable=False)
    file_size = Column(BigInteger, nullable=False)
    upload_status = Column(Enum(UploadStatus), default=UploadStatus.PENDING, nullable=False)
    created_at = Column(DateTime, default=datetime.utcnow, nullable=False)

    user = relationship("User", back_populates="recordings")
    device = relationship("Device", back_populates="recordings")
    upload_logs = relationship("UploadLog", back_populates="recording", cascade="all, delete-orphan")

class UploadLog(Base):
    __tablename__ = "upload_logs"

    id = Column(String(36), primary_key=True, default=lambda: str(uuid.uuid4()), index=True)
    recording_id = Column(String(36), ForeignKey("recordings.id", ondelete="CASCADE"), nullable=False, index=True)
    upload_status = Column(Enum(UploadStatus), nullable=False)
    timestamp = Column(DateTime, default=datetime.utcnow, nullable=False)
    error_code = Column(String(100), nullable=True)

    recording = relationship("Recording", back_populates="upload_logs")
