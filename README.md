# Quorum Raft Consensus

<p align="left">
  <img src="https://img.shields.io/badge/Domain-Distributed_Consensus-ED8B00?style=flat-square" alt="Consensus"/>
  <img src="https://img.shields.io/badge/Java-21%2B-ED8B00?style=flat-square" alt="Java"/>
  <img src="https://img.shields.io/badge/License-MIT-10B981?style=flat-square" alt="MIT"/>
</p>

**Quorum Raft Consensus** implements Raft-style **leader election safety**, term monotonicity, log up-to-date voting checks, and majority-quorum commit advancement in Java.

```mermaid
sequenceDiagram
  participant N1 as Node 1 (Candidate)
  participant N2 as Node 2 (Follower)
  participant N3 as Node 3 (Follower)
  N1->>N2: RequestVote(term=1)
  N1->>N3: RequestVote(term=1)
  N2-->>N1: VoteGranted=true
  N3-->>N1: VoteGranted=true
  Note over N1: Majority Quorum (2/3) -> LEADER
```

## Quickstart

```bash
python -m unittest discover -s tests -v
```
