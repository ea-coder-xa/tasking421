FROM swe-arena-base

RUN apt-get update && \
    apt-get install -y --no-install-recommends openjdk-21-jdk maven gradle && \
    rm -rf /var/lib/apt/lists/*

ENV JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
ENV PATH=$JAVA_HOME/bin:$PATH

ENV COMMIT_HASH=da3c1ed27eda275985322f78b2f42bb16dd924a9
ENV REPO_URL=https://github.com/qwakeley-teachx/zed-base.git
ENV REPO_NAME=zed-base

WORKDIR /testbed/${REPO_NAME}

RUN git init && \
    git remote add origin ${REPO_URL} && \
    git fetch --depth 1 origin ${COMMIT_HASH} && \
    git checkout FETCH_HEAD && \
    git remote remove origin
