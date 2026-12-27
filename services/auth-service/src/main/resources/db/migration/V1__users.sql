CREATE TABLE users (
    username varchar(50)  NOT NULL PRIMARY KEY,
    password varchar(500) NOT NULL,
    enabled  boolean      NOT NULL
);

CREATE TABLE authorities (
    username  varchar(50) NOT NULL REFERENCES users (username),
    authority varchar(50) NOT NULL,
    PRIMARY KEY (username, authority)
);
