# Notification data setup

Publish `database.rules.json` in Firebase Realtime Database Rules before testing the Firebase-backed notification sources. Existing classroom rules remain in place. The added rules let signed-in users manage only their own saved classrooms and schedule; published announcements are readable by signed-in users and writable by approved staff/professors.

## Saved classrooms

Students can save and remove rooms from the classroom directory. Saved room IDs are stored under their Firebase Auth UID:

```json
{
  "users": {
    "FIREBASE_AUTH_UID": {
      "savedClassrooms": {
        "FIREBASE_CLASSROOM_KEY": true
      }
    }
  }
}
```

The app creates and removes these entries from the classroom card's **Save** action. It creates a classroom-availability notification only when a saved room changes from occupied to vacant while the app is monitoring room updates.

## Class schedule

The notification reminder and Schedule screen read recurring entries at `/users/{uid}/schedule/{scheduleId}`. Times use the device's local time zone and 24-hour `HH:mm` format. Days are an array of `SUN`, `MON`, `TUE`, `WED`, `THU`, `FRI`, and/or `SAT`.

```json
{
  "users": {
    "FIREBASE_AUTH_UID": {
      "schedule": {
        "course-1": {
          "subject": "ADV 101",
          "room": "Room 202",
          "startTime": "08:00",
          "days": ["MON", "WED", "FRI"],
          "active": true,
          "updatedAt": 1796277600000
        }
      }
    }
  }
}
```

When the next class is within 15 minutes, the app adds an inbox item and schedules an Android reminder. Editing/removing schedule data cancels or replaces the pending reminder the next time the app receives that update.

## Announcements

Approved staff/professors can publish records under `/announcements/{announcementId}`:

```json
{
  "announcements": {
    "welcome": {
      "title": "Room schedule updated",
      "message": "Check the latest classroom schedule.",
      "publishedAt": 1796277600000,
      "active": true
    }
  }
}
```

Use millisecond timestamps for `publishedAt` and optional `updatedAt`. Set `active` to `false` to stop publishing an announcement to new notification inboxes.

Read and dismissed notification states are stored locally under a preference namespace for the signed-in UID, so the bell popup and full list share state on that device.
