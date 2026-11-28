from typing import List
from fastapi import APIRouter, Depends, HTTPException, status, Query
from sqlalchemy.orm import Session
from app.database.connection import get_db
from app.models.entities import Recording, User, UploadLog, UploadStatus
from app.schemas.schemas import (
    RecordingCreate,
    RecordingResponse,
    RecordingUpdateStatus,
    PresignedUrlResponse
)
from app.security.authorization import get_current_user
from app.services.storage import storage_service

router = APIRouter(prefix="/recordings", tags=["Recordings"])

@router.post("", response_model=RecordingResponse, status_code=status.HTTP_201_CREATED)
def create_recording_metadata(
    recording_in: RecordingCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    recording = Recording(
        user_id=current_user.id,
        device_id=recording_in.device_id,
        encrypted_caller_reference=recording_in.encrypted_caller_reference,
        recording_date=recording_in.recording_date,
        duration_seconds=recording_in.duration_seconds,
        encrypted_object_key=recording_in.encrypted_object_key,
        encryption_version=recording_in.encryption_version,
        file_size=recording_in.file_size,
        upload_status=UploadStatus.PENDING
    )
    db.add(recording)
    db.commit()
    db.refresh(recording)
    return RecordingResponse.model_validate(recording)

@router.get("", response_model=List[RecordingResponse])
def list_recordings(
    skip: int = Query(0, ge=0),
    limit: int = Query(50, ge=1, le=100),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    recordings = (
        db.query(Recording)
        .filter(Recording.user_id == current_user.id)
        .order_by(Recording.recording_date.desc())
        .offset(skip)
        .limit(limit)
        .all()
    )
    return [RecordingResponse.model_validate(r) for r in recordings]

@router.get("/{recording_id}/presigned-upload", response_model=PresignedUrlResponse)
def get_presigned_upload_url(
    recording_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    recording = db.query(Recording).filter(Recording.id == recording_id, Recording.user_id == current_user.id).first()
    if not recording:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Recording metadata not found.")

    url = storage_service.generate_presigned_upload_url(recording.encrypted_object_key)
    return PresignedUrlResponse(upload_url=url, expires_in_seconds=900)

@router.get("/{recording_id}/presigned-download", response_model=PresignedUrlResponse)
def get_presigned_download_url(
    recording_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    recording = db.query(Recording).filter(Recording.id == recording_id, Recording.user_id == current_user.id).first()
    if not recording:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Recording not found.")

    url = storage_service.generate_presigned_download_url(recording.encrypted_object_key)
    return PresignedUrlResponse(download_url=url, expires_in_seconds=900)

@router.patch("/{recording_id}/status", response_model=RecordingResponse)
def update_recording_status(
    recording_id: str,
    status_update: RecordingUpdateStatus,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    recording = db.query(Recording).filter(Recording.id == recording_id, Recording.user_id == current_user.id).first()
    if not recording:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Recording not found.")

    recording.upload_status = status_update.upload_status
    log = UploadLog(
        recording_id=recording.id,
        upload_status=status_update.upload_status,
        error_code=status_update.error_code
    )
    db.add(log)
    db.commit()
    db.refresh(recording)
    return RecordingResponse.model_validate(recording)

@router.delete("/{recording_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_recording(
    recording_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    recording = db.query(Recording).filter(Recording.id == recording_id, Recording.user_id == current_user.id).first()
    if not recording:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Recording not found.")

    # Delete ciphertext from S3
    storage_service.delete_object(recording.encrypted_object_key)

    # Delete metadata from DB
    db.delete(recording)
    db.commit()
    return None
