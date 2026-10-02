package com.rentbuild.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.ConversationResponse;
import com.rentbuild.dto.ConversationResponse.Person;
import com.rentbuild.dto.ConversationResponse.VehicleRef;
import com.rentbuild.dto.MessageResponse;
import com.rentbuild.dto.Times;
import com.rentbuild.entity.Conversation;
import com.rentbuild.entity.Message;
import com.rentbuild.entity.User;
import com.rentbuild.entity.Vehicle;
import com.rentbuild.exception.ForbiddenException;
import com.rentbuild.exception.NotFoundException;
import com.rentbuild.repository.ConversationRepository;
import com.rentbuild.repository.MessageRepository;
import com.rentbuild.repository.PhotoRef;
import com.rentbuild.repository.UnreadCount;
import com.rentbuild.repository.UserRepository;
import com.rentbuild.repository.VehiclePhotoRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final VehicleService vehicleService;
    private final VehiclePhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public ConversationService(ConversationRepository conversationRepository, MessageRepository messageRepository,
                               VehicleService vehicleService, VehiclePhotoRepository photoRepository,
                               UserRepository userRepository, Clock clock) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.vehicleService = vehicleService;
        this.photoRepository = photoRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional
    public ConversationResponse start(Long vehicleId, CurrentUser renter) {
        Vehicle vehicle = vehicleService.loadPublic(vehicleId);
        if (vehicle.isOwnedBy(renter.id())) {
            throw new ForbiddenException("You cannot message yourself about your own vehicle");
        }
        Conversation conversation = conversationRepository.findByVehicleIdAndRenterId(vehicleId, renter.id())
                .orElseGet(() -> create(vehicle, renter));
        return toResponses(List.of(conversation), renter.id()).get(0);
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> list(CurrentUser user) {
        return toResponses(conversationRepository.findForUser(user.id()), user.id());
    }

    @Transactional
    public List<MessageResponse> messages(Long conversationId, CurrentUser user) {
        Conversation conversation = loadForParticipant(conversationId, user);
        messageRepository.markRead(conversation.getId(), user.id(), LocalDateTime.now(clock));
        return messageRepository.findByConversationIdOrderBySentAtAscIdAsc(conversation.getId()).stream()
                .map(m -> MessageResponse.from(m, user.id()))
                .toList();
    }

    @Transactional
    public MessageResponse send(Long conversationId, String content, CurrentUser user) {
        Conversation conversation = loadForParticipant(conversationId, user);
        LocalDateTime now = LocalDateTime.now(clock);
        Message message = new Message(conversation, userRepository.getReferenceById(user.id()), content.trim(), now);
        messageRepository.save(message);
        conversation.setLastMessageAt(now);
        return new MessageResponse(message.getId(), user.id(), user.name(), message.getContent(), Times.riyadh(now), true);
    }

    @Transactional(readOnly = true)
    public long unreadCount(CurrentUser user) {
        return messageRepository.countAllUnread(user.id());
    }

    private Conversation create(Vehicle vehicle, CurrentUser renter) {
        try {
            return conversationRepository.saveAndFlush(
                    new Conversation(vehicle, userRepository.getReferenceById(renter.id()), vehicle.getOwner()));
        } catch (DataIntegrityViolationException e) {
            return conversationRepository.findByVehicleIdAndRenterId(vehicle.getId(), renter.id()).orElseThrow();
        }
    }

    private Conversation loadForParticipant(Long conversationId, CurrentUser user) {
        Conversation conversation = conversationRepository.findWithDetailsById(conversationId)
                .orElseThrow(() -> new NotFoundException("Conversation not found"));
        if (!conversation.hasParticipant(user.id())) {
            throw new ForbiddenException("You are not part of this conversation");
        }
        return conversation;
    }

    private List<ConversationResponse> toResponses(List<Conversation> conversations, Long userId) {
        if (conversations.isEmpty()) {
            return List.of();
        }
        List<Long> ids = conversations.stream().map(Conversation::getId).toList();
        Map<Long, Message> last = new HashMap<>();
        for (Message message : messageRepository.findLastMessages(ids)) {
            last.put(message.getConversation().getId(), message);
        }
        Map<Long, Long> unread = new HashMap<>();
        for (UnreadCount count : messageRepository.countUnread(ids, userId)) {
            unread.put(count.conversationId(), count.count());
        }
        Map<Long, Long> photos = new HashMap<>();
        List<Long> vehicleIds = conversations.stream().map(c -> c.getVehicle().getId()).distinct().toList();
        for (PhotoRef ref : photoRepository.findRefsByVehicleIds(vehicleIds)) {
            photos.putIfAbsent(ref.vehicleId(), ref.photoId());
        }
        return conversations.stream().map(c -> {
            Vehicle v = c.getVehicle();
            User other = c.otherParticipant(userId);
            Message lastMessage = last.get(c.getId());
            return new ConversationResponse(c.getId(),
                    new VehicleRef(v.getId(), v.getModel(), v.getCity().getLabel(), photos.get(v.getId())),
                    new Person(other.getId(), other.getName()),
                    c.getRenter().getId().equals(userId) ? "RENTER" : "OWNER",
                    lastMessage == null ? null : lastMessage.getContent(),
                    Times.riyadh(lastMessage == null ? null : lastMessage.getSentAt()),
                    unread.getOrDefault(c.getId(), 0L));
        }).toList();
    }
}
