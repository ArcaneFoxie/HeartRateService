# HRB (Wear OS Heart Rate → HTTP)

### Overview
A Wear OS app that reads heart rate from the watch sensor and posts it to a remote HTTP endpoint in JSON.

- Foreground service: `com.example.hrb.sensor.HeartRateService`
- Default endpoint: `http://192.168.1.118:5341/update`
- Payload example: `{ "bpm": 72.0, "timestamp": 1690000000000 }`
- On service start, an initial sentinel event is sent: `{ "bpm": -1.0, ... }`

### Requirements
- Wear OS watch/device: API 28+ (Android 9+)
- Android Studio

### Data Format
- Content-Type: `application/json`
- POST body example:
```
{ "bpm": 72.0, "timestamp": 1690000000000 }
```
- On service start, a sentinel event is posted:
```
{ "bpm": -1.0, "timestamp": 1690000000000 }
```

