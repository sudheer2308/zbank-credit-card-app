package com.zbank.gateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
@RestController
public class FallbackController {
 @RequestMapping("/fallback/{service}")
 public ResponseEntity<Map<String,Object>> fallback(@PathVariable String service) {
  Map<String,Object> body=new LinkedHashMap<>();
  body.put("timestamp",Instant.now().toString()); body.put("status",503);
  body.put("error","SERVICE_UNAVAILABLE"); body.put("service",service);
  body.put("message","The requested service is temporarily unavailable. Please retry shortly.");
  return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
 }
}
