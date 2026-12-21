```
graph LR
    %% Actors based on roles_and_personas
    ORG(["Trip Organizer (ORG)"])
    MEM(["Trip Member (MEM)"])
    NTA(["Non Technical Attendee (NTA)"])

    %% Actor Generalization
    ORG -.->|generalizes| MEM
    NTA -.->|generalizes| MEM

    subgraph SystemBoundary ["Travel Sync Workspace Platform"]
        %% Feature Area 1
        subgraph FA1 ["Feature Area 1: Authentication & Trip Access"]
        UC1["US-001/002: Authenticate & Login"]
        UC3["US-003: Create Trip Workspace"]
        UC4["US-004: Send Invitations"]
        UC5["US-005: Join Trip via Link"]
        UC6["US-006: Complete Guided Onboarding"]
        UC7["US-007: Manage Trip Privacy & Access"]
        end
        %% Feature Area 2
        subgraph FA2 ["Feature Area 2: Budgeting & Expense Splitting"]
            UC8["US-008: Log Shared Expense"]
            UC9["US-009: Split Expense (Even/Custom)"]
            UC10["US-010: View Running Balance"]
            UC11["US-011: View Simplified Balance Cards"]
            UC12["US-012: Settle Up Balances"]
        end

        %% Feature Area 3
        subgraph FA3 ["Feature Area 3: Shared Itinerary Calendar"]
            UC13["US-013: Add Event to Calendar"]
            UC14["US-014: Log Event and Cost Together"]
            UC15["US-015: View Chronological Agenda"]
        end

        %% Feature Area 4
        subgraph FA4 ["Feature Area 4: Shared Photo Gallery & Coordination"]
            UC16["US-016: Upload Trip Media"]
            UC17["US-017: Browse Gallery Lightbox"]
            UC18["US-018: View Activity Feed"]
            UC19["US-019: Post Contextual Comments"]
        end

    end

    %% Standard Trip Member Associations
    MEM --- UC1
    MEM --- UC5
    MEM --- UC8
    MEM --- UC10
    MEM --- UC13
    MEM --- UC16
    MEM --- UC17
    MEM --- UC18
    MEM --- UC19

    %% Specific Organizer Actions
    ORG --- UC3
    ORG --- UC4
    ORG --- UC7
    ORG --- UC12

    %% Specific Non-Technical Attendee Touchpoints
    NTA --- UC6
    NTA --- UC11
    NTA --- UC15

    %% UML Relationships between Use Cases
    UC9 -.->|<<extend>>| UC8
    UC14 -.->|<<include>>| UC13
    UC14 -.->|<<include>>| UC8
```