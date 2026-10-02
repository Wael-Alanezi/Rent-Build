package com.rentbuild.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.rentbuild.entity.Role;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.support.IntegrationTest;

class ConversationIT extends IntegrationTest {

    private User owner;
    private String ownerToken;
    private User renter;
    private String renterToken;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        owner = createUser(Role.OWNER);
        ownerToken = bearer(owner);
        renter = createUser(Role.RENTER);
        renterToken = bearer(renter);
        vehicle = createVehicle(owner);
    }

    @Test
    void renterAsksOwnerRepliesAndUnreadCountsUpdate() throws Exception {
        long conversationId = start(renterToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.otherParty.name").value(owner.getName()))
                .andExpect(jsonPath("$.myRole").value("RENTER"))
                .andReturn().getResponse().getContentAsString().transform(this::id);

        start(renterToken).andExpect(jsonPath("$.id").value(conversationId));

        send(renterToken, conversationId, "Is the excavator available next week?")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true));

        summary(ownerToken).andExpect(jsonPath("$.unreadMessages").value(1));
        mockMvc.perform(get("/api/conversations").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(jsonPath("$[0].id").value(conversationId))
                .andExpect(jsonPath("$[0].myRole").value("OWNER"))
                .andExpect(jsonPath("$[0].unreadCount").value(1))
                .andExpect(jsonPath("$[0].lastMessage").value("Is the excavator available next week?"));

        mockMvc.perform(get("/api/conversations/" + conversationId + "/messages").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].mine").value(false))
                .andExpect(jsonPath("$[0].senderName").value(renter.getName()));
        summary(ownerToken).andExpect(jsonPath("$.unreadMessages").value(0));

        send(ownerToken, conversationId, "Yes, from Sunday.").andExpect(status().isCreated());
        summary(renterToken).andExpect(jsonPath("$.unreadMessages").value(1));
        mockMvc.perform(get("/api/conversations/" + conversationId + "/messages").header(HttpHeaders.AUTHORIZATION, renterToken))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].content").value("Yes, from Sunday."));
    }

    @Test
    void outsidersCannotReadOrWrite() throws Exception {
        long conversationId = id(start(renterToken).andReturn().getResponse().getContentAsString());
        String strangerRenter = bearer(createUser(Role.RENTER));
        String strangerOwner = bearer(createUser(Role.OWNER));

        mockMvc.perform(get("/api/conversations/" + conversationId + "/messages").header(HttpHeaders.AUTHORIZATION, strangerRenter))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You are not part of this conversation"));
        send(strangerOwner, conversationId, "hello").andExpect(status().isForbidden());
        mockMvc.perform(get("/api/conversations").header(HttpHeaders.AUTHORIZATION, strangerRenter))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void onlyRentersStartConversationsAndAdminsHaveNoAccess() throws Exception {
        start(ownerToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only renters can start a conversation with an owner"));
        mockMvc.perform(get("/api/conversations").header(HttpHeaders.AUTHORIZATION, bearer(createUser(Role.ADMIN))))
                .andExpect(status().isForbidden());
    }

    @Test
    void emptyMessageIsRejectedWithFieldError() throws Exception {
        long conversationId = id(start(renterToken).andReturn().getResponse().getContentAsString());

        send(renterToken, conversationId, "   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.content").value("Write a message first"));
    }

    private ResultActions start(String token) throws Exception {
        return mockMvc.perform(post("/api/conversations").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("vehicleId", vehicle.getId()))));
    }

    private ResultActions send(String token, long conversationId, String content) throws Exception {
        return mockMvc.perform(post("/api/conversations/" + conversationId + "/messages")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("content", content))));
    }

    private ResultActions summary(String token) throws Exception {
        return mockMvc.perform(get("/api/summary").header(HttpHeaders.AUTHORIZATION, token));
    }

    private long id(String body) {
        return jsonMapper.readTree(body).get("id").asLong();
    }
}
