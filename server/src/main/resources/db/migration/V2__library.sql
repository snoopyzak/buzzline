-- Built-in quiz library: public, owned by nobody, playable by every host.

INSERT INTO quizzes (id, owner_id, title, description, emoji, is_public) VALUES
    ('1c96bcad-3ba6-50f8-884f-355386fe9a7d', NULL, 'Space Explorers', 'Planets, moons and missions. How well do you know our cosmic neighbourhood?', '🚀', TRUE);

INSERT INTO questions (id, quiz_id, position, text, choices, correct_index, time_limit) VALUES
    ('06920c11-917c-5adf-8009-9d6eccbc6216', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 0, 'Which planet is known as the Red Planet?', ARRAY['Venus', 'Mars', 'Jupiter', 'Mercury'], 1, 15),
    ('c05bd156-61a0-5e23-8aac-0e1c07e68d9d', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 1, 'What is the largest planet in our Solar System?', ARRAY['Saturn', 'Neptune', 'Jupiter', 'Earth'], 2, 15),
    ('586756d5-d07a-57ff-94e2-1ae15041e0a4', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 2, 'Roughly how long does sunlight take to reach Earth?', ARRAY['8 seconds', '8 minutes', '8 hours', '8 days'], 1, 20),
    ('738ed86a-46e6-5247-829e-eca7806f29dd', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 3, 'Which planet has the most known moons?', ARRAY['Jupiter', 'Saturn', 'Uranus', 'Mars'], 1, 20),
    ('86ee3a26-d825-5d3f-8d72-02b797c11fae', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 4, 'What was the first artificial satellite in orbit?', ARRAY['Explorer 1', 'Sputnik 1', 'Vostok 1', 'Telstar'], 1, 20),
    ('dfa2fc68-da5d-5d59-bd17-e6bb601b4864', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 5, 'In what year did humans first walk on the Moon?', ARRAY['1965', '1969', '1972', '1975'], 1, 15),
    ('60b821d1-39a7-5922-a0b5-6d29763a207e', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 6, 'What sits at the centre of the Milky Way?', ARRAY['A supermassive black hole', 'A neutron star', 'The Sun', 'A white dwarf'], 0, 20),
    ('6982ee04-5fc9-5081-87ab-5f97b61e6b78', '1c96bcad-3ba6-50f8-884f-355386fe9a7d', 7, 'Which is the hottest planet in the Solar System?', ARRAY['Mercury', 'Venus', 'Mars', 'Jupiter'], 1, 20);

INSERT INTO quizzes (id, owner_id, title, description, emoji, is_public) VALUES
    ('8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', NULL, 'Code & Computers', 'Bits, bytes and the people who built computing.', '💻', TRUE);

INSERT INTO questions (id, quiz_id, position, text, choices, correct_index, time_limit) VALUES
    ('042f04b8-3746-5581-862b-c88c88fcda7d', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 0, 'What does CPU stand for?', ARRAY['Central Processing Unit', 'Computer Power Unit', 'Core Program Utility', 'Central Peripheral Unit'], 0, 15),
    ('56b0d61f-efaa-5612-ab2b-9a04029a83f9', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 1, 'Which language runs natively in every web browser?', ARRAY['Python', 'JavaScript', 'C#', 'Ruby'], 1, 15),
    ('4ec646f2-abde-5737-8bfb-9ca34555212e', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 2, 'How many bits are in a byte?', ARRAY['4', '8', '16', '32'], 1, 10),
    ('1c85734b-3225-5ff9-a13b-3cb9c594c645', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 3, 'What does HTTP status 404 mean?', ARRAY['Server error', 'Not found', 'Forbidden', 'Moved permanently'], 1, 15),
    ('66d7698f-e11c-588a-bb32-18b6d5f13d17', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 4, 'Who wrote what is considered the first computer program?', ARRAY['Alan Turing', 'Ada Lovelace', 'Grace Hopper', 'Charles Babbage'], 1, 20),
    ('bb6b828e-92a5-599f-86b8-96c6489b3959', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 5, 'Which data structure is last in, first out?', ARRAY['Queue', 'Stack', 'Heap', 'Linked list'], 1, 15),
    ('883512d6-3847-581e-852a-09789c3bd055', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 6, 'In what year was the Linux kernel first released?', ARRAY['1985', '1991', '1995', '2000'], 1, 20),
    ('04e7a3d4-823c-5634-97a4-d01eea7c709d', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 7, 'What is 0b1010 in decimal?', ARRAY['8', '10', '12', '5'], 1, 20),
    ('a57b8082-ce71-5c21-a869-71050e01d526', '8cfdc7f1-4c93-50f3-a4c4-be197ac0dc4a', 8, 'Which git command uploads your commits to a remote?', ARRAY['git pull', 'git push', 'git commit', 'git fetch'], 1, 10);

INSERT INTO quizzes (id, owner_id, title, description, emoji, is_public) VALUES
    ('5b7ca706-1181-5d87-a8f8-bb1db4cfe915', NULL, 'Around the World', 'Capitals, oceans and wonders of the world.', '🌍', TRUE);

INSERT INTO questions (id, quiz_id, position, text, choices, correct_index, time_limit) VALUES
    ('db449d1d-c088-5884-956b-e7293f169005', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 0, 'What is the capital of Australia?', ARRAY['Sydney', 'Melbourne', 'Canberra', 'Perth'], 2, 15),
    ('fab7feb0-e568-56bc-9be8-168fdb91281b', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 1, 'Which is the largest ocean?', ARRAY['Atlantic', 'Indian', 'Pacific', 'Arctic'], 2, 10),
    ('b5185b4f-7c0f-5e82-bd14-3545d1a7e0c6', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 2, 'Which country has the largest population?', ARRAY['China', 'India', 'United States', 'Indonesia'], 1, 15),
    ('e19bcd5f-d939-54f4-9cb8-4824fdbf4a4c', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 3, 'Mount Everest sits on the border of Nepal and…', ARRAY['India', 'China', 'Bhutan', 'Pakistan'], 1, 15),
    ('e55b5e72-d9b1-5cf8-b097-7aaf2401aad7', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 4, 'What is the capital of Canada?', ARRAY['Toronto', 'Vancouver', 'Ottawa', 'Montreal'], 2, 15),
    ('aa6276ff-9ad6-5d29-a62f-1ad399456589', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 5, 'What is the largest hot desert on Earth?', ARRAY['Gobi', 'Kalahari', 'Sahara', 'Arabian'], 2, 15),
    ('a6cfbd10-09d5-5387-ad2e-6d6210fea263', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 6, 'How many continents are there in the most common model?', ARRAY['5', '6', '7', '8'], 2, 10),
    ('d9da2f90-3e09-56f1-ba84-ec09ee99a3f6', '5b7ca706-1181-5d87-a8f8-bb1db4cfe915', 7, 'In which country is Machu Picchu?', ARRAY['Mexico', 'Peru', 'Chile', 'Bolivia'], 1, 15);

INSERT INTO quizzes (id, owner_id, title, description, emoji, is_public) VALUES
    ('cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', NULL, 'Animal Kingdom', 'From octopus hearts to bird names: wild facts about wild things.', '🐾', TRUE);

INSERT INTO questions (id, quiz_id, position, text, choices, correct_index, time_limit) VALUES
    ('9f240234-4de8-5b77-afb8-ecb6da0c0d6a', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 0, 'What is the fastest land animal?', ARRAY['Lion', 'Cheetah', 'Pronghorn', 'Greyhound'], 1, 10),
    ('1d74b5da-4b7c-5ac9-8a1f-3fa2abf619d7', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 1, 'What is the largest animal alive today?', ARRAY['African elephant', 'Blue whale', 'Giraffe', 'Whale shark'], 1, 15),
    ('115a5918-2826-5a42-b9fe-2b001d68417e', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 2, 'How many hearts does an octopus have?', ARRAY['1', '2', '3', '4'], 2, 15),
    ('2a52200f-af7b-5b5b-8ede-454b47c68f5b', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 3, 'What is a group of crows called?', ARRAY['A pack', 'A murder', 'A parliament', 'A pod'], 1, 15),
    ('79791f71-5eb5-5d72-af00-97dfaeaf84d7', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 4, 'Which mammal can truly fly?', ARRAY['Flying squirrel', 'Bat', 'Sugar glider', 'Colugo'], 1, 15),
    ('06d60464-a123-5aea-9680-c4bf01565823', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 5, 'How many legs does a spider have?', ARRAY['6', '8', '10', '12'], 1, 10),
    ('a7f40d96-00cc-5932-bdba-eba89ad20dbf', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 6, 'What is the largest living bird?', ARRAY['Emu', 'Ostrich', 'Albatross', 'Condor'], 1, 15),
    ('c33ba53f-fefe-513a-a8b0-2cc76aed4453', 'cc1e8c2b-bfd9-584c-a96b-ea3efadf3a81', 7, 'What do giant pandas mostly eat?', ARRAY['Bamboo', 'Fish', 'Berries', 'Insects'], 0, 10);
