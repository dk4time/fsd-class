# Design: FSD-__ · <Assignment title>

**Student:** ______ · **Date:** ______ · **Stack:** Spring Boot · MongoDB · React

---

## 1. The business rule (write this first)
> _Copy the critical rule exactly from your sheet._

- In one sentence, what must the system never allow?
- Which record and which action does it apply to?
- Does it depend on time? If yes, which timestamp, and is it server time?
- How will two requests at the same moment be stopped from both passing the check?

## 2. Actors
| Actor | Human or system | Description |
|---|---|---|
| | | |

## 3. Role–permission matrix
✅ allowed · ❌ rejected by the API · 🔸 allowed with a condition (write the condition)

| Capability | ROLE_1 | ROLE_2 | ROLE_3 |
|---|---|---|---|
| | | | |

## 4. Business rules
| ID | Rule | HTTP status | Error code |
|---|---|---|---|
| BR-01 | | | |

## 5. Statuses and transitions
```mermaid
stateDiagram-v2
    [*] --> STATUS_A : CREATE (ROLE)
    STATUS_A --> STATUS_B : ACTION (ROLE)
```

| From | Action | Allowed actor | To | Conditions | Side effects |
|---|---|---|---|---|---|
| | | | | | |

**Transitions that must be rejected:**
-

## 6. Assumptions
| # | Decision | Why |
|---|---|---|
| A-1 | | |

## 7. Collections
### `<collection_name>`
| Field | Type | Required | Rules / notes |
|---|---|---|---|
| `_id` | ObjectId | ✅ | |

**Embed or reference decisions:**
| Data | Decision | Reason |
|---|---|---|
| | | |

## 8. Index plan
| Collection | Index (ESR order) | Options | Serves query |
|---|---|---|---|
| | | | |

## 9. How the database backs each rule
| Rule | Service check | Database mechanism |
|---|---|---|
| | | |

## 10. API contract (draft)
| Method | Path | Role | Body | Success | Errors |
|---|---|---|---|---|---|
| POST | `/api/auth/register` | public | | 201 | 400, 409 |
| POST | `/api/auth/login` | public | | 200 | 401 |

## 11. Screens (one line each)
| Page | Role | What it shows | Actions |
|---|---|---|---|
| | | | |
