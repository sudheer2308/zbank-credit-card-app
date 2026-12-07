package com.zbank.application.service;

import com.zbank.application.dto.SupportCallbackRequest;
import com.zbank.application.dto.SupportCallbackResponse;
import com.zbank.application.entity.SupportCallback;
import com.zbank.application.repository.SupportCallbackRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SupportCallbackService {
    private final SupportCallbackRepository repository;

    public SupportCallbackResponse create(SupportCallbackRequest request, String customerId) {
        SupportCallback callback = new SupportCallback();
        callback.setCustomerId(customerId);
        callback.setPhone(request.phone().trim());
        callback.setPreferredTime(request.preferredTime().trim());
        callback.setTopic(request.topic().trim());
        return SupportCallbackResponse.from(repository.save(callback));
    }

    public List<SupportCallbackResponse> list() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(SupportCallbackResponse::from).toList();
    }
}
