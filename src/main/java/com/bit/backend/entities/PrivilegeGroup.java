package com.bit.backend.entities;

import jakarta.persistence.*;

@Entity
@Table(name = "auth_groups")
public class PrivilegeGroup extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "group_name", nullable = false, length = 100)
    private String groupName;
    @Column(name = "group_description", length = 255)
    private String groupDescription;
    @Column(name = "status", columnDefinition = "INT DEFAULT 1")
    private int status;

    public PrivilegeGroup() {
    }

    public PrivilegeGroup(Long id, String groupName, String groupDescription, int status) {
        this.id = id;
        this.groupName = groupName;
        this.groupDescription = groupDescription;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getGroupDescription() {
        return groupDescription;
    }

    public void setGroupDescription(String groupDescription) {
        this.groupDescription = groupDescription;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }
}
