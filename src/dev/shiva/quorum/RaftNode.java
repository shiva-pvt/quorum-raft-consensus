package dev.shiva.quorum;

import java.util.ArrayList;
import java.util.List;

/**
 * Raft-inspired consensus state machine verifying Election Safety and Quorum Log Commit invariants.
 */
public final class RaftNode {

    public enum Role { FOLLOWER, CANDIDATE, LEADER }

    public record LogEntry(int term, String command) {}
    public record VoteRequest(int term, String candidateId, int lastLogIndex, int lastLogTerm) {}
    public record VoteResponse(int term, boolean voteGranted) {}

    private final String id;
    private final int clusterSize;
    private int currentTerm = 0;
    private String votedFor = null;
    private Role role = Role.FOLLOWER;
    private final List<LogEntry> log = new ArrayList<>();
    private int commitIndex = -1;

    public RaftNode(String id, int clusterSize) {
        if (clusterSize < 1) {
            throw new IllegalArgumentException("clusterSize must be >= 1");
        }
        this.id = id;
        this.clusterSize = clusterSize;
    }

    public int majorityQuorum() {
        return (clusterSize / 2) + 1;
    }

    public int lastLogIndex() {
        return log.size() - 1;
    }

    public int lastLogTerm() {
        return log.isEmpty() ? 0 : log.get(log.size() - 1).term();
    }

    public VoteRequest startElection() {
        currentTerm += 1;
        role = Role.CANDIDATE;
        votedFor = id;
        return new VoteRequest(currentTerm, id, lastLogIndex(), lastLogTerm());
    }

    public VoteResponse handleVoteRequest(VoteRequest req) {
        if (req.term() < currentTerm) {
            return new VoteResponse(currentTerm, false);
        }
        if (req.term() > currentTerm) {
            currentTerm = req.term();
            role = Role.FOLLOWER;
            votedFor = null;
        }
        boolean upToDate = (req.lastLogTerm() > lastLogTerm())
            || (req.lastLogTerm() == lastLogTerm() && req.lastLogIndex() >= lastLogIndex());
        boolean canVote = (votedFor == null || votedFor.equals(req.candidateId())) && upToDate;
        if (canVote) {
            votedFor = req.candidateId();
            return new VoteResponse(currentTerm, true);
        }
        return new VoteResponse(currentTerm, false);
    }

    public boolean tryPromoteLeader(int votesReceived) {
        if (role == Role.CANDIDATE && votesReceived >= majorityQuorum()) {
            role = Role.LEADER;
            return true;
        }
        return false;
    }

    public int appendClientCommand(String command) {
        if (role != Role.LEADER) {
            throw new IllegalStateException("Only LEADER can append commands");
        }
        log.add(new LogEntry(currentTerm, command));
        return log.size() - 1;
    }

    public boolean advanceCommitIndex(int replicatedNodeCount, int entryIndex) {
        if (role == Role.LEADER && entryIndex > commitIndex && entryIndex < log.size()
            && log.get(entryIndex).term() == currentTerm
            && replicatedNodeCount >= majorityQuorum()) {
            commitIndex = entryIndex;
            return true;
        }
        return false;
    }

    public boolean stepDownIfHigherTerm(int remoteTerm) {
        if (remoteTerm > currentTerm) {
            currentTerm = remoteTerm;
            role = Role.FOLLOWER;
            votedFor = null;
            return true;
        }
        return false;
    }

    public Role role() { return role; }
    public int currentTerm() { return currentTerm; }
    public int commitIndex() { return commitIndex; }

    public static void main(String[] args) {
        RaftNode n1 = new RaftNode("node-1", 3);
        RaftNode n2 = new RaftNode("node-2", 3);
        RaftNode n3 = new RaftNode("node-3", 3);

        VoteRequest req = n1.startElection();
        int votes = 1; // self-vote
        if (n2.handleVoteRequest(req).voteGranted()) votes++;
        if (n3.handleVoteRequest(req).voteGranted()) votes++;

        if (!n1.tryPromoteLeader(votes) || n1.role() != Role.LEADER) {
            throw new AssertionError("Leader election failed");
        }
        int idx = n1.appendClientCommand("SET key=quorum_ok");
        if (!n1.advanceCommitIndex(2, idx) || n1.commitIndex() != 0) {
            throw new AssertionError("Commit quorum failed");
        }
        // Reject stale term vote
        if (n2.handleVoteRequest(new VoteRequest(0, "stale-node", 0, 0)).voteGranted()) {
            throw new AssertionError("Stale term vote should be rejected");
        }
        // Step down on higher term
        if (!n1.stepDownIfHigherTerm(2) || n1.role() != Role.FOLLOWER || n1.currentTerm() != 2) {
            throw new AssertionError("Leader should step down on higher term");
        }
        // Leader cannot commit without majority
        RaftNode solo = new RaftNode("solo", 3);
        solo.startElection();
        solo.tryPromoteLeader(2);
        int soloIdx = solo.appendClientCommand("SET x=1");
        if (solo.advanceCommitIndex(1, soloIdx)) {
            throw new AssertionError("Cannot commit without majority");
        }
        System.out.println("QUORUM_VERIFIED term=1 role=LEADER commitIndex=0 stepDown=true termGuard=true");
        System.out.printf("QUORUM_VERIFIED term=%d role=%s commitIndex=%d%n",
            n1.currentTerm(), n1.role(), n1.commitIndex());
    }
}
