Feature: Adding nodes to the builder
  In this feature nodes are appended to the network builder

  Background: I have several nodes in the builder
    Given an empty network builder
    Then I add the following nodes:
      | A | A+ | A- |
      | B | B+ | B- |
      | C | C+ | C- |
      | D | D+ | D- |
    Then And define each node's parent structure:
      | B | A |
      | C | B |
      | D | C |


  Scenario Outline: Adding a new, stateless node to the network
    When adding a stateless node "<node_name>" with parent "<parent_name>"
    Then ensuring all nodes are set in the builder
    Then building the network will fail with a network structure exception
    Examples:
      | node_name | parent_name |
      | G         | A           |

  Scenario Outline: Adding a new node with non-conflicting states, connected to the network
    Given I add the following node with states:
      | <node_name> | <state_name_1> | <state_name_2> |
    Then connecting "<node_name>" to its parent "<parent_node_name>"
    Then ensuring all nodes are set in the builder
    Then building the network will succeed
    Examples:
      | node_name | state_name_1 | state_name_2 | parent_node_name |
      | G         | G+           | G-           | D                |
