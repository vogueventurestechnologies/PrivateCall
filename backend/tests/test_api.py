import pytest
from datetime import datetime
from fastapi.testclient import TestClient
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from app.main import app
from app.database.connection import Base, get_db

SQLALCHEMY_DATABASE_URL = "sqlite:///./test_privatecall_full.db"

engine = create_engine(SQLALCHEMY_DATABASE_URL, connect_args={"check_same_thread": False})
TestingSessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)

Base.metadata.create_all(bind=engine)

def override_get_db():
    db = TestingSessionLocal()
    try:
        yield db
    finally:
        db.close()

app.dependency_overrides[get_db] = override_get_db
client = TestClient(app)

def test_health_check():
    response = client.get("/")
    assert response.status_code == 200
    assert response.json()["status"] == "healthy"
    assert response.json()["zero_knowledge"] is True

def test_full_lifecycle_auth_recordings_and_deletion():
    email = "lifecycle_test@privatecall.internal"
    password = "SecuredPassword789!"

    # 1. Register user
    reg_resp = client.post("/api/v1/auth/register", json={"email": email, "password": password})
    assert reg_resp.status_code in [201, 400]
    token = reg_resp.json()["access_token"]
    headers = {"Authorization": f"Bearer {token}"}

    # 2. Verify /me
    me_resp = client.get("/api/v1/auth/me", headers=headers)
    assert me_resp.status_code == 200
    assert me_resp.json()["email"] == email

    # 3. Create zero-knowledge recording metadata
    rec_payload = {
        "encrypted_caller_reference": "enc_ref_hash_unknown_call_001",
        "recording_date": datetime.now().isoformat(),
        "duration_seconds": 45,
        "encrypted_object_key": "users/u123/recordings/rec_001.enc",
        "encryption_version": "aes-256-gcm-v1",
        "file_size": 256000
    }
    create_rec_resp = client.post("/api/v1/recordings", json=rec_payload, headers=headers)
    assert create_rec_resp.status_code == 201
    recording_data = create_rec_resp.json()
    rec_id = recording_data["id"]
    assert recording_data["upload_status"] == "pending"

    # 4. Request presigned upload URL
    presigned_up_resp = client.get(f"/api/v1/recordings/{rec_id}/presigned-upload", headers=headers)
    assert presigned_up_resp.status_code == 200
    assert presigned_up_resp.json()["upload_url"] is not None

    # 5. Update upload status to completed
    status_patch_resp = client.patch(
        f"/api/v1/recordings/{rec_id}/status",
        json={"upload_status": "completed"},
        headers=headers
    )
    assert status_patch_resp.status_code == 200
    assert status_patch_resp.json()["upload_status"] == "completed"

    # 6. Request presigned download URL
    presigned_down_resp = client.get(f"/api/v1/recordings/{rec_id}/presigned-download", headers=headers)
    assert presigned_down_resp.status_code == 200
    assert presigned_down_resp.json()["download_url"] is not None

    # 7. List recordings
    list_resp = client.get("/api/v1/recordings", headers=headers)
    assert list_resp.status_code == 200
    assert len(list_resp.json()) >= 1

    # 8. Delete specific recording
    del_rec_resp = client.delete(f"/api/v1/recordings/{rec_id}", headers=headers)
    assert del_rec_resp.status_code == 204

    # 9. Verify deleted recording returns 404
    get_del_resp = client.get(f"/api/v1/recordings/{rec_id}/presigned-download", headers=headers)
    assert get_del_resp.status_code == 404

    # 10. Delete account (Cascade deletion compliance)
    del_account_resp = client.delete("/api/v1/account/me", headers=headers)
    assert del_account_resp.status_code == 204

    # 11. Subsequent access with token should fail
    post_del_resp = client.get("/api/v1/auth/me", headers=headers)
    assert post_del_resp.status_code == 401

def test_unauthorized_access_rejected():
    resp = client.get("/api/v1/recordings")
    assert resp.status_code == 401
