```
graph TD
    %% Styling Definitions
    classDef client fill:#e0f2fe,stroke:#0284c7,stroke-width:2px;
    classDef backend fill:#fef3c7,stroke:#d97706,stroke-width:2px;
    classDef database fill:#dcfce7,stroke:#16a34a,stroke-width:2px;
    classDef external fill:#f3e8ff,stroke:#9333ea,stroke-width:2px;

    %% Client Layer (Vercel)
    subgraph ClientTier ["Client Tier (Hosted on Vercel)"]
        UI["Next.js Web Application\n(React, Tailwind CSS)"]:::client
        State["Client State & Cache\n(TanStack Query / Axios)"]:::client
        BrowserStorage[("Browser Storage\n(JWT Auth Token)")]:::client

        UI <--> State
        State <--> BrowserStorage
    end

    %% API Layer (Railway)
    subgraph BackendTier ["Application Tier (Spring Boot on Railway)"]
        Gateway["Security & Auth Filter\n(Spring Security + JWT Validator)"]:::backend
        
        subgraph Controllers ["REST API Controllers"]
            TripCtrl["TripController"]:::backend
            ExpCtrl["ExpenseController"]:::backend
            CalCtrl["CalendarController"]:::backend
            MediaCtrl["MediaController"]:::backend
        end

        subgraph Services ["Business Logic Layer"]
            TripService["TripService\n(Access Control & Invites)"]:::backend
            SettleService["SettlementService\n(Greedy Debt Algorithm)"]:::backend
            CalService["CalendarService\n(Itinerary & Cost Linking)"]:::backend
            MediaService["MediaService\n(Upload Ticket Signer)"]:::backend
        end

        Repo["Data Access Layer\n(Spring Data JPA / Hibernate)"]:::backend

        Gateway --> Controllers
        TripCtrl --> TripService
        ExpCtrl --> SettleService
        CalCtrl --> CalService
        MediaCtrl --> MediaService

        TripService --> Repo
        SettleService --> Repo
        CalService --> Repo
        MediaService --> Repo
    end

    %% Database Tier (Railway)
    subgraph DataTier ["Persistence Tier (Railway)"]
        MySQL[("MySQL Database\n(Users, Trips, Splits, Events, Metadata)")]:::database
        Repo <-->|JDBC / SQL| MySQL
    end

    %% External Cloud Services
    subgraph ExternalTier ["External Cloud Services"]
        Storage["Cloud Object Storage\n(Cloudinary / AWS S3)"]:::external
        Mailer["Transactional Mail Service\n(Resend / SMTP)"]:::external
    end

    %% Inter-Tier Communications
    State -->|1. HTTPS / REST with Bearer JWT| Gateway
    MediaService -.->|2. Generate Pre-signed Upload URL| UI
    UI -->|3. Direct Media Binary Upload| Storage
    TripService -.->|4. Dispatch Invite Emails| Mailer
```