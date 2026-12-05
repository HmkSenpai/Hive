package com.example.hive.protocol.payload;

import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.User;
import java.util.ArrayList;
import java.util.List;

/**
 * Payloads liés aux groupes et à la recherche d'utilisateurs.
 */
public final class GroupPayloads {

    private GroupPayloads() {
    }

    public static class GroupListResponse {
        public List<Group> groups = new ArrayList<>();

        public GroupListResponse() {
        }

        public GroupListResponse(List<Group> groups) {
            this.groups = groups != null ? groups : new ArrayList<>();
        }
    }

    public static class GroupCreateRequest {
        public String name;
        public List<Long> memberIds = new ArrayList<>();

        public GroupCreateRequest() {
        }

        public GroupCreateRequest(String name, List<Long> memberIds) {
            this.name = name;
            this.memberIds = memberIds != null ? memberIds : new ArrayList<>();
        }
    }

    public static class GroupResponse {
        public Group group;

        public GroupResponse() {
        }

        public GroupResponse(Group group) {
            this.group = group;
        }
    }

    public static class GroupIdRequest {
        public long groupId;

        public GroupIdRequest() {
        }

        public GroupIdRequest(long groupId) {
            this.groupId = groupId;
        }
    }

    public static class GroupMembersResponse {
        public List<User> members = new ArrayList<>();

        public GroupMembersResponse() {
        }

        public GroupMembersResponse(List<User> members) {
            this.members = members != null ? members : new ArrayList<>();
        }
    }

    public static class GroupAddMemberRequest {
        public long groupId;
        public long userId;

        public GroupAddMemberRequest() {
        }

        public GroupAddMemberRequest(long groupId, long userId) {
            this.groupId = groupId;
            this.userId = userId;
        }
    }

    public static class DirectOpenRequest {
        public long userId;

        public DirectOpenRequest() {
        }

        public DirectOpenRequest(long userId) {
            this.userId = userId;
        }
    }

    public static class UserSearchRequest {
        public String query;

        public UserSearchRequest() {
        }

        public UserSearchRequest(String query) {
            this.query = query;
        }
    }

    public static class UserSearchResponse {
        public List<User> users = new ArrayList<>();

        public UserSearchResponse() {
        }

        public UserSearchResponse(List<User> users) {
            this.users = users != null ? users : new ArrayList<>();
        }
    }
}
