---
name: requirement-analyse-phase
description: 'Analyzes product requirements and acts as a product owner to split large requirements into actionable tasks and subtasks.'
---

# Requirement Analyse Phase — Skill

Purpose
- This skill captures a repeatable, product-owner style workflow for taking an incoming requirement and turning it into a prioritized, estimable set of tasks (epics → features → stories → tasks). Use this skill when a new requirement, feature request, or change request is provided and you need a production-ready breakdown for planning, estimation, and handoff to engineering.

How to use
- Load this skill when presented with a requirement description (brief or long form). Follow the steps below to clarify, analyze, split, and produce the deliverables (user stories, acceptance criteria, task list, dependencies, rough estimates, and risk/assumption log).

Workflow (step-by-step)
1. Quick intake and context
   - Restate the requirement in one clear sentence.
   - Ask up to 3 clarifying questions if any essential information is missing (actors, scope boundaries, target users, platform constraints).

2. Identify stakeholders and personas
   - List stakeholders (e.g., end-users, admins, third-party systems) and primary personas.
   - Capture business goals for the requirement and measurable success criteria.

3. Decompose into outcomes and acceptance criteria
   - Turn requirement into 1–3 measurable outcomes.
   - For each outcome, define clear acceptance criteria (Gherkin-style where helpful).

4. Define non-functional requirements and constraints
   - Performance targets, availability, security, legal/privacy, localization, browsers/devices, data retention, and throughput expectations.

5. Map data and integration surface
   - Sketch essential data objects and fields required.
   - List external systems, APIs, or services that must be integrated.

6. Split into backlog hierarchy
   - Epic(s): high-level capability the requirement delivers.
   - Feature(s): discrete chunks of functionality inside the epic.
   - User story(ies): deliverable slices valuable to a user (format: As a persona, I want action so that outcome).
   - Tasks/subtasks: engineering, QA, infra, migration, documentation, and deployment work.

7. Provide estimates and priorities
   - Provide a rough estimate per item (T-shirt sizes: XS/S/M/L/XL or story points) and a recommended priority (P0/P1/P2) with justification.

8. Identify dependencies and sequencing
   - Mark internal and external dependencies and suggest an implementation order.

9. Risk, assumptions and open questions
   - Produce a short risk log and list of assumptions. Add blocking questions for stakeholders.

10. Deliverables to hand off
   - Ready-to-create ticket templates for JIRA/GitHub (title, description, acceptance criteria, estimate, labels, assignee suggestions).
   - API contract sketch or example request/response if applicable.
   - Minimal DB change summary or migration steps if data changes required.

Output format (always produce all sections below)
- Summary: one-sentence restatement.
- Stakeholders & Personas: bullet list.
- Outcomes & Acceptance Criteria: enumerated.
- Non-functional & Constraints: bullet list.
- Data & Integrations: short models and endpoints.
- Backlog Breakdown: epics → features → user stories → tasks (each with description, acceptance criteria, estimate, priority, dependencies).
- Estimates & Timeline: suggested cadence and milestones.
- Risks & Assumptions: bullets with mitigation suggestions.
- Ready-to-create Tickets: for each story, a markdown ticket template the team can paste into JIRA/GitHub.

Templates and examples
- User story template:
  - Title: [As a persona] short action
  - Description: As a persona, I want action so that benefit.
  - Acceptance criteria:
    - Given context, when action, then expected outcome.
  - Estimate: S/M/L
  - Priority:P0/P1/P2

- Ticket example (Markdown):
  - Title: Implement product search API (As a shopper, I want to search products)
  - Body:
    - Summary: One-line summary
    - Acceptance criteria:
      1. Given..., When..., Then...
    - Tasks:
      - Backend: implement /search endpoint
      - Frontend: add search box and results page
      - QA: e2e test covers results ordering
    - Estimate: M
    - Labels: backend, frontend, api, priority/P0

Guidelines for splitting tasks
- Prefer vertical slices (end-to-end) for initial stories so stakeholders can see value early.
- Keep tasks under a single sprint-sized scope where possible. Split large tasks into subtasks with clear acceptance criteria.

Agent behaviour rules
- If the requirement lacks essential context, ask one focused clarifying question and stop (do not attempt to guess answers).
- Always produce acceptance criteria and at least one end-to-end story.
- When splitting, mark any items that require architectural/design approval as "architecture review" and include suggested reviewers.

When to escalate to the team
- If story implies cross-team dependencies, large data migrations, or security/regulatory impacts, flag for a design review and schedule a discovery spike.

Examples (short)
- Input requirement: "Add product recommendations on the product detail page based on browsing history." 
  - Outcome: Increase add-to-cart rate by surfacing personalized recommendations.
  - Epic: Product recommendations
  - Feature: Browsing-history-based recommendations
  - Stories:
    1. As a shopper, I want to see recommended products on the product page so that I discover related items. (Acceptance: recommendations show 4 items, exclude current product, response <200ms)
    2. Backend: compute recommendations from browsing history and expose an API. (Tasks: data collection, model/basic rules, API endpoint, caching)

Maintenance and updates
- Keep this SKILL.md up to date with any changes to your team's workflow (e.g., change of estimation scale or ticketing fields). Add team-specific templates inside the skill if required.

Contact & ownership
- Owner: Product/PO team (update contact or team handle here)



