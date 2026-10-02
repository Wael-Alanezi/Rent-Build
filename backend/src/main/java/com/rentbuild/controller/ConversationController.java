package com.rentbuild.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rentbuild.dto.ConversationResponse;
import com.rentbuild.dto.MessageResponse;
import com.rentbuild.dto.SendMessageRequest;
import com.rentbuild.dto.StartConversationRequest;
import com.rentbuild.entity.Role;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.security.CurrentUser;
import com.rentbuild.service.ConversationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    public List<ConversationResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return conversationService.list(user);
    }

    @PostMapping
    public ConversationResponse start(@Valid @RequestBody StartConversationRequest request,
                                      @AuthenticationPrincipal CurrentUser user) {
        if (!user.is(Role.RENTER)) {
            throw new ForbiddenException("Only renters can start a conversation with an owner");
        }
        return conversationService.start(request.vehicleId(), user);
    }

    @GetMapping("/{id}/messages")
    public List<MessageResponse> messages(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return conversationService.messages(id, user);
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@PathVariable Long id, @Valid @RequestBody SendMessageRequest request,
                                @AuthenticationPrincipal CurrentUser user) {
        return conversationService.send(id, request.content(), user);
    }
}
