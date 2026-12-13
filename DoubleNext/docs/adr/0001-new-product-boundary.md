# ADR 0001 — New product boundary

Status: Accepted

Decision:
Create a clean Android project at D:\DoubleNext. Do not reuse application source, UI, package IDs, databases or build outputs from DoubleMobile, DoubleAI, DoubleAI_V2, DoubleAI_V3 or LocusAndroid.

Allowed reuse:
- Read and study existing projects for lessons.
- Reuse generic ideas or code only after license/provenance review.
- Use upstream libraries as dependencies behind Double-owned interfaces.
- All user-visible product flows, application architecture, orchestration policy and data model are designed for Double.

Consequences:
- More initial work, but no legacy architecture constraint.
- Existing projects remain untouched.
- Third-party attribution and license inventory are mandatory.
