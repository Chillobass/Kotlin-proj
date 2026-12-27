#!/usr/bin/env python3
"""REST, gRPC and Kafka smoke test against an isolated Compose deployment."""

import base64
import datetime as dt
import json
import os
import subprocess
import time
import urllib.error
import urllib.request
import uuid

BASE = os.getenv("TENDERHUB_TEST_URL", "http://localhost:8080")
PASSWORD = "smoke-test-user1"


def request(method, path, expected, account=None, payload=None):
    data = None if payload is None else json.dumps(payload).encode()
    message = urllib.request.Request(BASE + path, data=data, method=method)
    if data is not None:
        message.add_header("Content-Type", "application/json")
    if account:
        token = base64.b64encode(":".join(account).encode()).decode()
        message.add_header("Authorization", "Basic " + token)
    try:
        with urllib.request.urlopen(message, timeout=8) as response:
            status, body = response.status, json.load(response)
    except urllib.error.HTTPError as error:
        status, body = error.code, json.load(error)
    statuses = expected if isinstance(expected, tuple) else (expected,)
    assert status in statuses, (method, path, status, expected, body)
    return body


def register(name):
    email = f"{name}-{uuid.uuid4()}@test.local"
    request("POST", "/api/v1/auth/register", 201, payload={"email": email, "password": PASSWORD, "displayName": name})
    return email, PASSWORD


def await_notice(account, tender_id, notice_type):
    deadline = time.monotonic() + 40
    last_error = None
    while time.monotonic() < deadline:
        try:
            page = request("GET", "/api/v1/notifications?size=100", 200, account)
            for item in page["items"]:
                if item["tenderId"] == tender_id and item["type"] == notice_type:
                    return item["id"]
        except (AssertionError, urllib.error.URLError) as error:
            last_error = error
        time.sleep(0.5)
    raise AssertionError(f"Missing {notice_type} for {tender_id}: {last_error}")


def compose(*args):
    subprocess.run(["docker", "compose", *args], check=True)


def main():
    admin = os.environ["ADMIN_EMAIL"], os.environ["ADMIN_PASSWORD"]
    owner, bidder = register("owner"), register("bidder")
    deadline = (dt.datetime.now(dt.timezone.utc) + dt.timedelta(days=2)).isoformat()
    created = request("POST", "/api/v1/tenders", 201, owner, {
        "title": "Интеграционный тест закупки",
        "description": "Сценарий REST, Kafka, gRPC",
        "category": "SUPPLIES",
        "maxPrice": 1000,
        "deadline": deadline,
        "weights": {"price": 60, "delivery": 30, "warranty": 10},
    })
    tender_id = created["id"]
    await_notice(admin, tender_id, "TENDER_SUBMITTED_FOR_REVIEW")
    approval = f"/api/v1/admin/tenders/{tender_id}/approve"
    request("POST", approval, 403, owner)

    compose("stop", "notifications", "kafka")
    try:
        failure = request("GET", "/api/v1/notifications", (503, 504), owner)
        assert failure["code"] in ("NOTIFICATIONS_UNAVAILABLE", "NOTIFICATIONS_TIMEOUT")
        assert request("POST", approval, 200, admin)["status"] == "OPEN"
        path = f"/api/v1/tenders/{tender_id}/bids"
        offer = {"price": 800, "deliveryDays": 10, "warrantyMonths": 0}
        request("POST", path, 201, bidder, offer)
        assert request("POST", path, 409, bidder, offer)["code"] == "BID_ALREADY_EXISTS"
    finally:
        compose("up", "-d", "kafka", "notifications")
    notice_id = await_notice(owner, tender_id, "TENDER_APPROVED")
    mark = f"/api/v1/notifications/{notice_id}/read"
    assert request("POST", mark, 404, bidder)["code"] == "NOTIFICATION_NOT_FOUND"
    assert request("POST", mark, 200, owner)["read"]
    assert request("GET", "/api/v1/notifications/unread-count", 200, owner)["unread"] == 0
    print("Passed: tender submission, moderation, Kafka outage and recovery, gRPC read, permission and duplicate errors")


if __name__ == "__main__":
    main()
