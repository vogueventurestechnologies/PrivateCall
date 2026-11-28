from fastapi import APIRouter, Depends, status
from sqlalchemy.orm import Session
from app.database.connection import get_db
from app.models.entities import User, Recording
from app.security.authorization import get_current_user
from app.services.storage import storage_service

router = APIRouter(prefix="/account", tags=["Account Management"])

@router.delete("/me", status_code=status.HTTP_204_NO_CONTENT)
def delete_account(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Permanently deletes user account, devices, metadata, and all encrypted S3 recordings.
    Complies with Google Play account deletion requirement.
    """
    # 1. Fetch all recordings to delete S3 objects
    recordings = db.query(Recording).filter(Recording.user_id == current_user.id).all()
    for rec in recordings:
        storage_service.delete_object(rec.encrypted_object_key)

    # 2. Cascade delete in database
    db.delete(current_user)
    db.commit()
    return None
