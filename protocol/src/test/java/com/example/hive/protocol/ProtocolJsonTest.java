package com.example.hive.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.hive.protocol.envelope.EventEnvelope;
import com.example.hive.protocol.envelope.RequestEnvelope;
import com.example.hive.protocol.envelope.ResponseEnvelope;
import com.example.hive.protocol.model.Attachment;
import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.GroupKind;
import com.example.hive.protocol.model.Message;
import com.example.hive.protocol.model.MessageKind;
import com.example.hive.protocol.model.Role;
import com.example.hive.protocol.model.User;
import com.example.hive.protocol.payload.EventPayloads;
import com.example.hive.protocol.payload.MessagePayloads;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProtocolJsonTest {

    @Test
    void serializesAndDeserializesEnvelopesAndModels() throws Exception {
        MessagePayloads.SendMessageRequest reqPayload = new MessagePayloads.SendMessageRequest(
                "c-1042", 12L, MessageKind.TEXT, "Cours à 10h en B2", List.of(301L));
        RequestEnvelope req = RequestEnvelope.of(MessageType.MESSAGE_SEND, "c-1042", reqPayload);

        String reqJson = ProtocolJson.toJson(req);
        RequestEnvelope parsedReq = ProtocolJson.fromJson(reqJson, RequestEnvelope.class);
        assertEquals(1, parsedReq.getV());
        assertEquals(MessageType.MESSAGE_SEND, parsedReq.getType());
        assertEquals("c-1042", parsedReq.getId());

        MessagePayloads.SendMessageRequest parsedPayload = ProtocolJson.fromJsonElement(
                parsedReq.getPayload(), MessagePayloads.SendMessageRequest.class);
        assertEquals(12L, parsedPayload.groupId);
        assertEquals(MessageKind.TEXT, parsedPayload.kind);
        assertEquals(List.of(301L), parsedPayload.attachmentIds);

        ResponseEnvelope err = ResponseEnvelope.error(
                MessageType.MESSAGE_SEND, "c-1042", ErrorCode.NOT_A_MEMBER, "Vous n'appartenez pas à ce groupe.");
        ResponseEnvelope parsedErr = ProtocolJson.fromJson(ProtocolJson.toJson(err), ResponseEnvelope.class);
        assertFalse(parsedErr.isOk());
        assertEquals(ErrorCode.NOT_A_MEMBER, parsedErr.getError().getCode());

        Message msg = new Message(
                90211L,
                "c-1042",
                12L,
                7L,
                MessageKind.FILE,
                "Voici le TP",
                List.of(new Attachment(301L, "tp3.pdf", "application/pdf", 482113L, null)),
                1767225600000L);
        EventEnvelope evt = EventEnvelope.of(MessageType.EVT_MESSAGE, 8841L, new EventPayloads.MessageEvent(msg));
        EventEnvelope parsedEvt = ProtocolJson.fromJson(ProtocolJson.toJson(evt), EventEnvelope.class);
        assertEquals(8841L, parsedEvt.getSeq());
        assertTrue(parsedEvt.getPayload().has("message"));

        User u = new User(7L, "21A001", "NGONO", "Marie", Role.STUDENT, 3L);
        User parsedU = ProtocolJson.fromJson(ProtocolJson.toJson(u), User.class);
        assertEquals(Role.STUDENT, parsedU.getRole());
        assertEquals(3L, parsedU.getSalleId());

        Group g = new Group(12L, "ITT2-IR", GroupKind.ROOM, null, 38, 1767225600000L);
        Group parsedG = ProtocolJson.fromJson(ProtocolJson.toJson(g), Group.class);
        assertNotNull(parsedG);
        assertEquals(GroupKind.ROOM, parsedG.getKind());
    }
}
